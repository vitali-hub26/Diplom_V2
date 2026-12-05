package ru.forma;

import jakarta.persistence.*;
import java.time.LocalDate;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Entity
class DemoInstall extends Row {}

@Component
@Order(20)
@ConditionalOnProperty(name = "forma.demo", havingValue = "true")
class Demo implements ApplicationRunner {
  @PersistenceContext EntityManager em;

  Staff find(String login) {
    return em.createQuery("from Staff where login=:login", Staff.class)
        .setParameter("login", login)
        .getSingleResult();
  }

  @Transactional
  public void run(ApplicationArguments args) {
    if (!em.createQuery("from DemoInstall", DemoInstall.class).getResultList().isEmpty()) return;
    Staff manager = find("manager"), gip = find("gip"), worker = find("engineer");
    for (var values :
        new String[][] {
          {
            "Реконструкция набережной",
            "Дирекция городских пространств",
            "ПР-024",
            "Конструктивные решения",
            "Расчёт подпорной стены"
          },
          {
            "Деловой центр «Север»",
            "Север Девелопмент",
            "ПР-031",
            "Архитектурные решения",
            "План типового этажа"
          }
        }) {
      var p = new Project();
      p.title = values[0];
      p.customer = values[1];
      p.contractNo = values[2];
      p.manager = manager;
      p.engineer = gip;
      p.deadline = LocalDate.now().plusMonths(3);
      em.persist(p);
      var m = new Member();
      m.project = p;
      m.person = worker;
      m.specialty = "Инженер-проектировщик";
      em.persist(m);
      var t = new WorkItem();
      t.project = p;
      t.title = values[4];
      t.section = values[3];
      t.assignee = worker;
      t.requirements = "Подготовить материалы раздела и передать главному инженеру на проверку.";
      t.deadline = LocalDate.now().plusDays(7);
      t.status = "Назначена";
      em.persist(t);
    }
    em.persist(new DemoInstall());
  }
}
