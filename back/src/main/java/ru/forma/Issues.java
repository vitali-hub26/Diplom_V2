package ru.forma;

import jakarta.persistence.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Entity
class IssuedSet extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne(optional = false)
  public Staff author;

  public String recipient;
  public LocalDateTime created = LocalDateTime.now();
  @ManyToMany public List<Revision> revisions = new ArrayList<>();
}

@RestController
@Transactional
class Issues {
  @PersistenceContext EntityManager em;
  final Workspace data;

  Issues(Workspace data) {
    this.data = data;
  }

  @PostMapping("/api/projects/{id}/issues")
  Object issue(@PathVariable long id, @Valid @RequestBody Workspace.Message msg) {
    var p = data.access(id);
    var s = data.me();
    Workspace.allowed(data.same(p.manager, s));
    Workspace.valid(msg.text().length() <= 200, "Сократите название получателя");
    var current =
        data.query(
            Revision.class,
            "from Revision r where r.document.project=?1 and r.document.kind in"
                + " ('Проектная','Рабочая','Смета') and r.revision=(select max(v.revision) from"
                + " Revision v where v.document=r.document) order by r.document.id",
            p);
    Workspace.valid(
        !current.isEmpty() && current.stream().allMatch(v -> v.status.equals("Согласован")),
        "Для выпуска согласуйте актуальные редакции всех выходных документов");
    var issue = new IssuedSet();
    issue.project = p;
    issue.author = s;
    issue.recipient = msg.text();
    issue.revisions.addAll(current);
    em.persist(issue);
    data.event(
        p, null, null, "Выпуск", "Комплект №" + issue.id + " подготовлен для " + issue.recipient);
    return Map.of("id", issue.id);
  }

  @GetMapping("/api/issues/{id}/zip")
  void download(@PathVariable long id, HttpServletResponse response) throws IOException {
    var issue = data.get(IssuedSet.class, id);
    var p = data.access(issue.project.id);
    var s = data.me();
    Workspace.allowed(data.lead(p, s) || s.job.equals("DIRECTOR"));
    response.setContentType("application/zip");
    response.setHeader(
        "Content-Disposition", "attachment; filename=project-" + p.id + "-issue-" + id + ".zip");
    try (var zip = new ZipOutputStream(response.getOutputStream())) {
      for (var v : issue.revisions) {
        zip.putNextEntry(new ZipEntry(v.document.id + "-r" + v.revision + "-" + v.filename));
        Files.copy(data.fileOf(v), zip);
        zip.closeEntry();
      }
    }
  }
}
