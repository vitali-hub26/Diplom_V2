package ru.forma;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@Transactional
public class Workspace {
  @PersistenceContext EntityManager em;
  final Path files;
  final BCryptPasswordEncoder passwords;

  Workspace(@Value("${forma.files}") String path, BCryptPasswordEncoder passwords) {
    files = Path.of(path).toAbsolutePath();
    this.passwords = passwords;
  }

  static void require(boolean ok, HttpStatus status, String message) {
    if (!ok) throw new ResponseStatusException(status, message);
  }

  static void allowed(boolean ok) {
    require(ok, HttpStatus.FORBIDDEN, "Недостаточно прав");
  }

  static void valid(boolean ok, String message) {
    require(ok, HttpStatus.BAD_REQUEST, message);
  }

  <T> T get(Class<T> type, long id) {
    T value = em.find(type, id);
    require(value != null, HttpStatus.NOT_FOUND, "Запись не найдена");
    return value;
  }

  <T> List<T> query(Class<T> type, String hql, Object... args) {
    var q = em.createQuery(hql, type);
    for (int i = 0; i < args.length; i++) q.setParameter(i + 1, args[i]);
    return q.getResultList();
  }

  Staff me() {
    return query(
            Staff.class,
            "from Staff where login=?1",
            SecurityContextHolder.getContext().getAuthentication().getName())
        .getFirst();
  }

  boolean same(Row a, Row b) {
    return a.id.equals(b.id);
  }

  boolean lead(Project p, Staff s) {
    return same(p.manager, s) || same(p.engineer, s);
  }

  List<Member> team(Project p) {
    return query(Member.class, "from Member where project=?1 order by id", p);
  }

  Project access(long id) {
    var p = get(Project.class, id);
    var s = me();
    allowed(
        s.job.equals("DIRECTOR")
            || lead(p, s)
            || team(p).stream().anyMatch(m -> same(m.person, s)));
    return p;
  }

  void assignable(Project p, Staff s) {
    valid(
        team(p).stream().anyMatch(m -> same(m.person, s)),
        "Исполнитель должен входить в команду проекта");
  }

  void event(Project p, WorkItem t, Document d, String category, String message) {
    Entry e = new Entry();
    e.project = p;
    e.task = t;
    e.document = d;
    e.category = category;
    e.message = message;
    e.author = me();
    em.persist(e);
    var people = new HashSet<Staff>(List.of(p.manager, p.engineer));
    if (t != null) people.add(t.assignee);
    else team(p).forEach(m -> people.add(m.person));
    people.remove(e.author);
    for (var s : people) {
      Notice n = new Notice();
      n.event = e;
      n.recipient = s;
      em.persist(n);
    }
  }

  @GetMapping("/home")
  Object home() {
    var s = me();
    var projects =
        s.job.equals("DIRECTOR")
            ? query(Project.class, "from Project order by id desc")
            : query(
                Project.class,
                "select distinct p from Project p left join Member m on m.project=p where"
                    + " p.manager=?1 or p.engineer=?1 or m.person=?1 order by p.id desc",
                s);
    var directory =
        s.job.equals("MANAGER") || s.job.equals("ADMIN")
            ? query(Staff.class, "from Staff order by name")
            : List.of();
    return Map.of(
        "user",
        s,
        "projects",
        projects,
        "staff",
        directory,
        "notices",
        query(Notice.class, "from Notice where recipient=?1 order by id desc", s));
  }

  @PostMapping("/notices/{id}/read")
  void read(@PathVariable long id) {
    var n = get(Notice.class, id);
    allowed(same(n.recipient, me()));
    n.seen = true;
  }

  record Account(
      @NotBlank @Size(max = 60) String name,
      @Pattern(regexp = "[a-zA-Z0-9._-]{3,48}") @NotNull String login,
      @Pattern(regexp = "MANAGER|GIP|WORKER|ADMIN|DIRECTOR") @NotNull String job,
      @Size(min = 12, max = 64) @NotNull String password) {}

  @PostMapping("/accounts")
  Staff account(@Valid @RequestBody Account a) {
    allowed(me().job.equals("ADMIN"));
    valid(query(Staff.class, "from Staff where login=?1", a.login).isEmpty(), "Логин занят");
    Staff s = new Staff();
    s.name = a.name;
    s.login = a.login;
    s.job = a.job;
    s.password = passwords.encode(a.password);
    em.persist(s);
    return s;
  }

  record Plan(
      @NotBlank @Size(max = 180) String title,
      @NotBlank @Size(max = 180) String customer,
      @NotBlank @Size(max = 100) String contractNo,
      @NotNull LocalDate deadline,
      long engineer) {}

  @PostMapping("/projects")
  Project create(@Valid @RequestBody Plan data) {
    var s = me();
    allowed(s.job.equals("MANAGER"));
    var p = new Project();
    p.manager = s;
    plan(p, data);
    em.persist(p);
    event(p, null, null, "Проект", "Проект открыт");
    return p;
  }

  void plan(Project p, Plan data) {
    var gip = get(Staff.class, data.engineer);
    valid(gip.job.equals("GIP"), "Выберите главного инженера");
    p.engineer = gip;
    p.title = data.title;
    p.customer = data.customer;
    p.contractNo = data.contractNo;
    p.deadline = data.deadline;
  }

  @PutMapping("/projects/{id}")
  void edit(@PathVariable long id, @Valid @RequestBody Plan data) {
    var p = access(id);
    allowed(same(p.manager, me()));
    plan(p, data);
    event(p, null, null, "Проект", "Параметры проекта изменены");
  }

  @GetMapping("/projects/{id}")
  Object detail(@PathVariable long id) {
    var p = access(id);
    var s = me();
    boolean all = lead(p, s) || s.job.equals("DIRECTOR");
    var tasks =
        query(WorkItem.class, "from WorkItem where project=?1 order by deadline,id", p).stream()
            .filter(t -> all || same(t.assignee, s))
            .toList();
    return Map.of(
        "project",
        p,
        "team",
        team(p),
        "tasks",
        tasks,
        "documents",
        query(Document.class, "from Document where project=?1 order by id desc", p),
        "versions",
        query(Revision.class, "from Revision where document.project=?1 order by id desc", p),
        "issues",
        all
            ? query(IssuedSet.class, "from IssuedSet where project=?1 order by id desc", p).stream()
                .map(i -> Map.of("id", i.id, "recipient", i.recipient, "created", i.created))
                .toList()
            : List.of(),
        "history",
        query(Entry.class, "from Entry where project=?1 order by id desc", p).stream()
            .filter(e -> all || e.task == null || same(e.task.assignee, s))
            .toList());
  }

  record Assignment(long person, @NotBlank @Size(max = 100) String specialty) {}

  @PostMapping("/projects/{id}/team")
  void member(@PathVariable long id, @Valid @RequestBody Assignment a) {
    var p = access(id);
    allowed(same(p.manager, me()));
    var s = get(Staff.class, a.person);
    valid(s.job.equals("WORKER"), "Выберите специалиста");
    var m = team(p).stream().filter(x -> same(x.person, s)).findFirst().orElseGet(Member::new);
    m.project = p;
    m.person = s;
    m.specialty = a.specialty;
    em.persist(m);
    event(p, null, null, "Команда", s.name + " · " + m.specialty);
  }

  record TaskData(
      @NotBlank @Size(max = 180) String title,
      @NotBlank @Size(max = 100) String section,
      @Size(max = 2000) @NotBlank String requirements,
      long assignee,
      @NotNull LocalDate deadline) {}

  @PostMapping("/projects/{id}/tasks")
  WorkItem task(@PathVariable long id, @Valid @RequestBody TaskData a) {
    var p = access(id);
    allowed(lead(p, me()));
    var t = new WorkItem();
    t.project = p;
    t.status = "Назначена";
    setTask(t, a);
    em.persist(t);
    event(p, t, null, "Задача", "Назначена: " + t.title + " · " + t.assignee.name);
    return t;
  }

  void setTask(WorkItem t, TaskData a) {
    var s = get(Staff.class, a.assignee);
    assignable(t.project, s);
    t.assignee = s;
    t.title = a.title;
    t.section = a.section;
    t.requirements = a.requirements;
    t.deadline = a.deadline;
  }

  @PutMapping("/tasks/{id}")
  void reassign(@PathVariable long id, @Valid @RequestBody TaskData a) {
    var t = get(WorkItem.class, id);
    allowed(lead(t.project, me()));
    setTask(t, a);
    event(
        t.project,
        t,
        null,
        "Планирование",
        "План обновлён · " + t.assignee.name + " · " + t.deadline);
  }

  record Message(@NotBlank @Size(max = 1500) String text) {}

  @PostMapping("/tasks/{id}/status")
  void status(@PathVariable long id, @Valid @RequestBody Message data) {
    var t = get(WorkItem.class, id);
    var s = me();
    allowed(lead(t.project, s) || same(t.assignee, s));
    em.lock(t, LockModeType.PESSIMISTIC_WRITE);
    valid(Set.of("В работе", "Проблема", "Выполнена").contains(data.text), "Неизвестный статус");
    if (data.text.equals("Выполнена")) {
      allowed(lead(t.project, s));
      var revisions =
          query(
              Revision.class,
              "from Revision r where r.document.task=?1 and r.revision=(select max(v.revision) from"
                  + " Revision v where v.document=r.document)",
              t);
      valid(
          !revisions.isEmpty() && revisions.stream().allMatch(v -> v.status.equals("Согласован")),
          "Согласуйте текущие версии документов задачи");
    }
    t.status = data.text;
    event(t.project, t, null, "Статус", data.text);
  }

  @PostMapping("/tasks/{id}/comments")
  void comment(@PathVariable long id, @Valid @RequestBody Message data) {
    var t = get(WorkItem.class, id);
    allowed(lead(t.project, me()) || same(t.assignee, me()));
    event(t.project, t, null, "Комментарий", data.text);
  }

  @PostMapping("/projects/{id}/changes")
  void change(
      @PathVariable long id,
      @RequestParam(required = false) Long document,
      @Valid @RequestBody Message data) {
    var p = access(id);
    allowed(!me().job.equals("DIRECTOR"));
    var d = document == null ? null : get(Document.class, document);
    valid(d == null || same(d.project, p), "Документ другого проекта");
    event(p, null, d, "Изменение", data.text);
  }

  @PostMapping("/projects/{id}/documents")
  Revision upload(
      @PathVariable long id,
      @RequestParam(required = false) Long task,
      @RequestParam(required = false) Long document,
      @RequestParam(defaultValue = "") String title,
      @RequestParam(defaultValue = "") String designation,
      @RequestParam(defaultValue = "Проектная") String kind,
      @RequestParam String label,
      @RequestParam MultipartFile file)
      throws java.io.IOException {
    var p = access(id);
    var s = me();
    Document d;
    valid(
        !file.isEmpty() && !label.isBlank() && label.length() <= 80,
        "Укажите файл и обозначение версии");
    if (document != null) {
      d = get(Document.class, document);
      valid(same(d.project, p), "Документ другого проекта");
      allowed(lead(p, s) || same(d.author, s) || (d.task != null && same(d.task.assignee, s)));
      em.lock(d, LockModeType.PESSIMISTIC_WRITE);
    } else {
      valid(
          !title.isBlank()
              && title.length() <= 180
              && !designation.isBlank()
              && designation.length() <= 100,
          "Проверьте название и обозначение");
      valid(
          Set.of("Проектная", "Рабочая", "Смета", "Исходные данные", "Техническое задание")
              .contains(kind),
          "Неизвестный тип");
      d = new Document();
      d.project = p;
      d.author = s;
      d.title = title;
      d.designation = designation;
      d.kind = kind;
      if (task != null) {
        d.task = get(WorkItem.class, task);
        valid(same(d.task.project, p), "Задача другого проекта");
        allowed(lead(p, s) || same(d.task.assignee, s));
      } else allowed(lead(p, s));
      em.persist(d);
    }
    if (d.task != null) em.lock(d.task, LockModeType.PESSIMISTIC_WRITE);
    var v = new Revision();
    v.document = d;
    v.uploader = s;
    v.label = label;
    v.status = "На проверке";
    v.revision = query(Revision.class, "from Revision where document=?1", d).size() + 1;
    v.filename =
        Objects.toString(file.getOriginalFilename(), "document")
            .replaceAll("[\\p{Cntrl}/\\\\]", "_");
    valid(!v.filename.isBlank() && v.filename.length() <= 180, "Некорректное имя файла");
    v.storageKey = UUID.randomUUID().toString();
    Files.createDirectories(files);
    var target = fileOf(v);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) target.toFile().delete();
          }
        });
    file.transferTo(target);
    em.persist(v);
    if (d.task != null) d.task.status = "На проверке";
    event(p, d.task, d, "Версия", d.designation + " · редакция " + v.revision);
    return v;
  }

  Path fileOf(Revision v) {
    return files.resolve(v.storageKey);
  }

  @GetMapping("/versions/{id}/file")
  ResponseEntity<FileSystemResource> download(@PathVariable long id) {
    var v = get(Revision.class, id);
    access(v.document.project.id);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(
            "Content-Disposition",
            ContentDisposition.attachment()
                .filename(v.filename, StandardCharsets.UTF_8)
                .build()
                .toString())
        .body(new FileSystemResource(fileOf(v)));
  }

  record Decision(boolean approve, @Size(max = 1500) String remark) {}

  @PostMapping("/versions/{id}/review")
  void review(@PathVariable long id, @Valid @RequestBody Decision data) {
    var v = get(Revision.class, id);
    var d = v.document;
    var p = d.project;
    var s = me();
    allowed(lead(p, s));
    em.lock(d, LockModeType.PESSIMISTIC_WRITE);
    em.refresh(v);
    var latest =
        query(Revision.class, "from Revision where document=?1 order by revision desc", d)
            .getFirst();
    require(
        same(v, latest) && v.status.equals("На проверке"),
        HttpStatus.CONFLICT,
        "Версия уже проверена или заменена");
    valid(data.approve || (data.remark != null && !data.remark.isBlank()), "Введите замечание");
    if (data.approve) {
      for (var prior :
          query(
              Revision.class,
              "from Revision where document=?1 and status='На доработку' and resolvedByRevision is"
                  + " null",
              d)) {
        prior.resolvedByRevision = v.revision;
      }
    }
    if (d.task != null) em.lock(d.task, LockModeType.PESSIMISTIC_WRITE);
    v.status = data.approve ? "Согласован" : "На доработку";
    v.remark = data.remark;
    v.reviewer = s;
    v.reviewed = LocalDateTime.now();
    if (!data.approve && d.task != null) d.task.status = "На доработку";
    event(p, d.task, d, "Проверка", v.status + " · " + Objects.toString(v.remark, ""));
  }
}
