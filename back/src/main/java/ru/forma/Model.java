package ru.forma;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.*;

@MappedSuperclass
abstract class Row {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;
}

@Entity
class Staff extends Row {
  @Column(unique = true, nullable = false)
  public String login;

  public String name, job;
  @JsonIgnore public String password;
}

@Entity
class Project extends Row {
  public String title, customer, contractNo;
  public LocalDate deadline;

  @ManyToOne(optional = false)
  public Staff manager;

  @ManyToOne(optional = false)
  public Staff engineer;
}

@Entity
@Table(
    name = "project_member",
    uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "person_id"}))
class Member extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne(optional = false)
  public Staff person;

  public String specialty;
}

@Entity
class WorkItem extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne(optional = false)
  public Staff assignee;

  public String title, section, status;

  @Column(length = 2000)
  public String requirements;

  public LocalDate deadline;
  public LocalDate created = LocalDate.now();
}

@Entity
class Document extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne public WorkItem task;

  @ManyToOne(optional = false)
  public Staff author;

  public String title, designation, kind;
}

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"document_id", "revision"}))
class Revision extends Row {
  @ManyToOne(optional = false)
  public Document document;

  @ManyToOne(optional = false)
  public Staff uploader;

  @ManyToOne public Staff reviewer;
  public int revision;
  public Integer resolvedByRevision;
  public String filename, label, status;
  @JsonIgnore public String storageKey;

  @Column(length = 2000)
  public String remark;

  public LocalDateTime created = LocalDateTime.now(), reviewed;
}

@Entity
class Entry extends Row {
  @ManyToOne(optional = false)
  public Project project;

  @ManyToOne public WorkItem task;
  @ManyToOne public Document document;

  @ManyToOne(optional = false)
  public Staff author;

  public String category;

  @Column(length = 2000)
  public String message;

  public LocalDateTime created = LocalDateTime.now();
}

@Entity
class Notice extends Row {
  @ManyToOne(optional = false)
  public Staff recipient;

  @ManyToOne(optional = false)
  public Entry event;

  public boolean seen;
}
