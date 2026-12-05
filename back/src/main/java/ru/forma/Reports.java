package ru.forma;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Entity
class ReportRun extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne(optional = false)
  public Staff author;

  public LocalDate periodStart, periodEnd;
  public String kind;
  public LocalDateTime created = LocalDateTime.now();
}

@RestController
@Transactional
class Reports {
  final Workspace data;

  Reports(Workspace data) {
    this.data = data;
  }

  record Request(
      @NotNull @Pattern(regexp = "Сроки задач|Загрузка сотрудников|Реестр версий") String kind,
      LocalDate from,
      LocalDate to) {
    boolean includes(LocalDate date) {
      return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }
  }

  @PostMapping("/api/projects/{id}/reports")
  Object generate(@PathVariable long id, @Valid @RequestBody Request req) {
    var p = data.access(id);
    var s = data.me();
    Workspace.allowed(data.lead(p, s) || s.job.equals("DIRECTOR"));
    Workspace.valid(
        req.from == null || req.to == null || !req.from.isAfter(req.to),
        "Проверьте границы периода");
    List<List<?>> rows = new ArrayList<>();
    List<String> headers;
    if (req.kind.equals("Реестр версий")) {
      headers = List.of("Обозначение", "Редакция", "Дата загрузки", "Результат проверки");
      for (var v :
          data.query(Revision.class, "from Revision where document.project=?1 order by id desc", p))
        if (req.includes(v.created.toLocalDate()))
          rows.add(List.of(v.document.designation, v.label, v.created.toLocalDate(), v.status));
    } else {
      var tasks =
          data
              .query(WorkItem.class, "from WorkItem where project=?1 order by deadline,id", p)
              .stream()
              .filter(t -> req.includes(t.deadline))
              .toList();
      if (req.kind.equals("Сроки задач")) {
        headers = List.of("Задача", "Исполнитель", "Срок", "Статус");
        for (var t : tasks) rows.add(List.of(t.title, t.assignee.name, t.deadline, t.status));
      } else {
        headers = List.of("Исполнитель", "Назначено", "Завершено", "Просрочено");
        for (var m : data.team(p)) {
          var own = tasks.stream().filter(t -> data.same(t.assignee, m.person)).toList();
          rows.add(
              List.of(
                  m.person.name,
                  own.size(),
                  own.stream().filter(t -> t.status.equals("Выполнена")).count(),
                  own.stream()
                      .filter(
                          t ->
                              !t.status.equals("Выполнена") && t.deadline.isBefore(LocalDate.now()))
                      .count()));
        }
      }
    }
    var run = new ReportRun();
    run.project = p;
    run.author = s;
    run.kind = req.kind;
    run.periodStart = req.from;
    run.periodEnd = req.to;
    save(run);
    return Map.of("run", run, "headers", headers, "rows", rows);
  }

  @PersistenceContext EntityManager em;

  void save(ReportRun run) {
    em.persist(run);
  }
}
