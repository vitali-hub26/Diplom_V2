package ru.forma;

import jakarta.persistence.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class App {
  public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }

  @GetMapping("/api/csrf")
  public Object csrf(CsrfToken token) {
    return java.util.Map.of("token", token.getToken(), "header", token.getHeaderName());
  }

  @Bean
  BCryptPasswordEncoder encoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecurityFilterChain security(HttpSecurity h) throws Exception {
    return h.authorizeHttpRequests(
            a -> a.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/register").permitAll()
                .requestMatchers("/api/csrf", "/error").permitAll().anyRequest().authenticated())
        .exceptionHandling(e -> e.authenticationEntryPoint((q, r, x) -> r.setStatus(401)))
        .formLogin(
            f ->
                f.loginProcessingUrl("/api/login")
                    .successHandler((q, r, a) -> r.setStatus(204))
                    .failureHandler((q, r, e) -> r.setStatus(401)))
        .logout(l -> l.logoutUrl("/api/logout").logoutSuccessHandler((q, r, a) -> r.setStatus(204)))
        .build();
  }
}

@Component
@org.springframework.core.annotation.Order(10)
class Accounts implements UserDetailsService, ApplicationRunner {
  @PersistenceContext EntityManager em;
  final BCryptPasswordEncoder encoder;
  final String initial;
  final Environment environment;

  Accounts(
      BCryptPasswordEncoder encoder,
      @Value("${forma.password}") String initial,
      Environment environment) {
    this.encoder = encoder;
    this.initial = initial;
    this.environment = environment;
  }

  public UserDetails loadUserByUsername(String login) {
    var staff =
        em
            .createQuery("from Staff where login=:login", Staff.class)
            .setParameter("login", login)
            .getResultList()
            .stream()
            .findFirst()
            .orElseThrow(() -> new UsernameNotFoundException("Учётная запись"));
    return User.withUsername(staff.login).password(staff.password).roles(staff.job).build();
  }

  @Transactional
  public void run(ApplicationArguments args) {
    if (em.createQuery("select count(s) from Staff s", Long.class).getSingleResult() > 0) return;
    if (initial.length() < 12)
      throw new IllegalStateException("INITIAL_PASSWORD должен содержать минимум 12 символов");
    for (var data :
        new String[][] {
          {"manager", "Марина Волкова", "MANAGER"},
          {"gip", "Алексей Белов", "GIP"},
          {"engineer", "Ирина Орлова", "WORKER"},
          {"estimator", "Олег Серов", "WORKER"},
          {"director", "Директор бюро", "DIRECTOR"},
          {"admin", "Администратор", "ADMIN"}
        }) {
      Staff s = new Staff();
      s.login = data[0];
      s.name = data[1];
      s.job = data[2];
      String password =
          environment.getProperty(
              "BOOTSTRAP_" + s.login.toUpperCase(java.util.Locale.ROOT), initial);
      if (password.length() < 12)
        throw new IllegalStateException("Слишком короткий пароль " + s.login);
      s.password = encoder.encode(password);
      em.persist(s);
    }
  }
}
