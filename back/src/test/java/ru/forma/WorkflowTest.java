package ru.forma;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.*;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:forma;MODE=MySQL;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "forma.files=${java.io.tmpdir}/forma-test-${random.uuid}",
      "forma.password=TestPassOnly2026"
    })
@AutoConfigureMockMvc
class WorkflowTest {
  @Autowired MockMvc http;
  @Autowired ObjectMapper json;

  JsonNode json(MvcResult r) throws Exception {
    return json.readTree(r.getResponse().getContentAsByteArray());
  }

  JsonNode postAs(String uri, String who, Map<String, ?> data, int expected) throws Exception {
    var result =
        http.perform(
                post(uri)
                    .with(user(who))
                    .with(csrf())
                    .contentType("application/json")
                    .content(json.writeValueAsBytes(data)))
            .andExpect(status().is(expected))
            .andReturn();
    return result.getResponse().getContentAsByteArray().length == 0 ? null : json(result);
  }

  long staff(JsonNode directory, String login) {
    for (var s : directory) if (s.get("login").asText().equals(login)) return s.get("id").asLong();
    throw new AssertionError(login);
  }

  @Test
  void accessAndCsrf() throws Exception {
    http.perform(get("/api/home")).andExpect(status().isUnauthorized());
    http.perform(post("/api/projects").with(user("manager"))).andExpect(status().isForbidden());
    http.perform(
            post("/api/login")
                .with(csrf())
                .param("username", "manager")
                .param("password", "TestPassOnly2026"))
        .andExpect(status().isNoContent());
  }

  @Test
  void publicRegistrationIsCsrfProtectedAndCannotGrantPrivileges() throws Exception {
    var data = json.writeValueAsBytes(Map.of("name", "Новый пользователь", "login", "test_new",
        "password", "NewPassword2026!", "job", "ADMIN"));
    http.perform(post("/api/register").contentType("application/json").content(data))
        .andExpect(status().isForbidden());
    http.perform(post("/api/register").with(csrf()).contentType("application/json").content(data))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.login").value("test_new"))
        .andExpect(jsonPath("$.password").doesNotExist());
    http.perform(post("/api/register").with(csrf()).contentType("application/json").content(data))
        .andExpect(status().isConflict());
    var login = http.perform(post("/api/login").with(csrf()).param("username", "test_new")
        .param("password", "NewPassword2026!"))
        .andExpect(status().isNoContent()).andReturn();
    var session = (org.springframework.mock.web.MockHttpSession) login.getRequest().getSession(false);
    http.perform(get("/api/home").session(session)).andExpect(status().isOk())
        .andExpect(jsonPath("$.user.job").value("WORKER"))
        .andExpect(jsonPath("$.projects").isEmpty()).andExpect(jsonPath("$.staff").isEmpty());
    http.perform(post("/api/accounts").session(session).with(csrf()).contentType("application/json")
        .content(json.writeValueAsBytes(Map.of("name","Test","login","bad_user","job","ADMIN","password","NewPassword2026!"))))
        .andExpect(status().isForbidden());
    http.perform(post("/api/register").with(csrf()).contentType("application/json")
        .content(json.writeValueAsBytes(Map.of("name","Test","login","bad_pass","password","short"))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void revisedDocumentCanBeAcceptedAndTaskClosed() throws Exception {
    var directory =
        json(http.perform(get("/api/home").with(user("manager"))).andReturn()).get("staff");
    long engineer = staff(directory, "engineer");
    var plan =
        Map.of(
            "title",
            "Мост",
            "customer",
            "Бюро",
            "contractNo",
            "Д-12",
            "deadline",
            "2027-03-15",
            "engineer",
            staff(directory, "gip"));
    String project = "/api/projects/" + postAs("/api/projects", "manager", plan, 200).get("id");
    http.perform(get(project).with(user("engineer"))).andExpect(status().isForbidden());
    postAs(
        project + "/team", "manager", Map.of("person", engineer, "specialty", "Конструктор"), 200);
    var task =
        postAs(
            project + "/tasks",
            "gip",
            Map.of(
                "title",
                "Опоры",
                "requirements",
                "Расчёт нагрузок",
                "assignee",
                engineer,
                "section",
                "КР",
                "deadline",
                "2027-02-01"),
            200);
    var file = new MockMultipartFile("file", "drawing.txt", "text/plain", "revision-1".getBytes());
    var v =
        json(
            http.perform(
                    multipart(project + "/documents")
                        .file(file)
                        .param("title", "Опоры")
                        .param("designation", "КР-1")
                        .param("label", "А")
                        .param("task", task.get("id").asText())
                        .with(user("engineer"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn());
    String first = "/api/versions/" + v.get("id");
    http.perform(get(first + "/file").with(user("estimator"))).andExpect(status().isForbidden());
    http.perform(get(first + "/file").with(user("gip")))
        .andExpect(status().isOk())
        .andExpect(content().bytes(file.getBytes()));
    postAs(first + "/review", "engineer", Map.of("approve", true), 403);
    postAs(first + "/review", "gip", Map.of("approve", false, "remark", "Уточнить нагрузку"), 200);
    var next =
        json(
            http.perform(
                    multipart(project + "/documents")
                        .file(
                            new MockMultipartFile(
                                "file", "new.txt", "text/plain", "revision-2".getBytes()))
                        .param("document", v.at("/document/id").asText())
                        .param("label", "Б")
                        .with(user("engineer"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn());
    assertEquals(2, next.get("revision").asInt());
    postAs(first + "/review", "gip", Map.of("approve", true), 409);
    String done = "/api/tasks/" + task.get("id") + "/status";
    postAs(done, "manager", Map.of("text", "Выполнена"), 400);
    postAs("/api/versions/" + next.get("id") + "/review", "gip", Map.of("approve", true), 200);
    postAs(done, "manager", Map.of("text", "Выполнена"), 200);
    var detail = json(http.perform(get(project).with(user("engineer"))).andReturn());
    assertEquals(2, detail.at("/versions/1/resolvedByRevision").asInt());
    assertEquals("Выполнена", detail.at("/tasks/0/status").asText());
    assertFalse(detail.toString().contains("storageKey"));
    var report =
        postAs(
            project + "/reports",
            "director",
            Map.of("kind", "Сроки задач", "from", "2027-01-01", "to", "2027-02-28"),
            200);
    assertEquals("Опоры", report.at("/rows/0/0").asText());
    postAs(project + "/reports", "engineer", Map.of("kind", "Сроки задач"), 403);
    postAs(project + "/issues", "engineer", Map.of("text", "Заказчик"), 403);
    var issue = postAs(project + "/issues", "manager", Map.of("text", "Заказчик"), 200);
    var archive =
        http.perform(get("/api/issues/" + issue.get("id") + "/zip").with(user("manager")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(archive))) {
      assertTrue(zip.getNextEntry().getName().endsWith("r2-new.txt"));
      assertArrayEquals("revision-2".getBytes(), zip.readAllBytes());
    }
  }
}
