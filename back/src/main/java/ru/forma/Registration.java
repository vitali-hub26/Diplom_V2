package ru.forma;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class Registration {
  @PersistenceContext EntityManager em;
  private final BCryptPasswordEncoder passwords;

  Registration(BCryptPasswordEncoder passwords) { this.passwords = passwords; }

  record NewAccount(
      @NotBlank @Size(max = 60) String name,
      @NotNull @Pattern(regexp = "[a-zA-Z0-9._-]{3,48}") String login,
      @NotNull @Size(min = 12, max = 64) String password) {
    @Override public String toString() { return "NewAccount[redacted]"; }
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  public Map<String, String> register(@Valid @RequestBody NewAccount data) {
    if (data.password().getBytes(StandardCharsets.UTF_8).length > 72)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Пароль не должен превышать 72 байта UTF-8");
    String login = data.login().toLowerCase(Locale.ROOT);
    if (Set.of("manager", "gip", "engineer", "estimator", "director", "admin").contains(login)
        || !em.createQuery("from Staff where lower(login)=:login", Staff.class)
            .setParameter("login", login).setMaxResults(1).getResultList().isEmpty())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Логин недоступен");
    Staff user = new Staff();
    user.login = login;
    user.name = data.name().strip();
    user.job = "WORKER"; // Never accept privileges from a public request.
    user.password = passwords.encode(data.password());
    try {
      em.persist(user);
      em.flush();
    } catch (PersistenceException e) {
      for (Throwable cause = e; cause != null; cause = cause.getCause()) {
        if (cause instanceof org.hibernate.exception.ConstraintViolationException)
          throw new ResponseStatusException(HttpStatus.CONFLICT, "Логин недоступен");
      }
      throw e;
    }
    return Map.of("login", login);
  }
}
