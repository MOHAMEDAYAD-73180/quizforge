package pl.vistula.quizforge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Starts the whole application on a random port with an in-memory H2 database and calls the REST API
 * over real HTTP, like the browser does. AI is switched off, so generation uses the rule-based generator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:quizforge-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.ai.api-key=",
        "app.demo.password="
})
class QuizForgeApiIntegrationTest {

    static final String TEXT = "Photosynthesis is the process plants use to turn light energy into chemical energy. "
            + "It takes place mainly in the Chloroplasts of leaf cells. "
            + "The green pigment Chlorophyll absorbs mostly blue and red light. "
            + "During the light reactions, water molecules are split and Oxygen is released as a by-product. "
            + "The Calvin cycle uses carbon dioxide from the air to build Glucose. "
            + "Plants absorb carbon dioxide through small pores called Stomata on the underside of leaves.";

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    record Response(int status, JsonNode body) {
    }

    private Response call(String method, String path, Object body, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        JsonNode json = r.body() == null || r.body().isBlank() ? null : mapper.readTree(r.body());
        return new Response(r.statusCode(), json);
    }

    private String registerTeacher() throws Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("email", "t-" + UUID.randomUUID() + "@test.pl")
                .put("displayName", "Test Teacher")
                .put("password", "secret123");
        Response r = call("POST", "/api/auth/register", body, null);
        assertEquals(201, r.status());
        return r.body().get("token").asText();
    }

    @Test
    void healthIsUp() throws Exception {
        Response r = call("GET", "/api/health", null, null);
        assertEquals(200, r.status());
        assertEquals("UP", r.body().get("database").asText());
    }

    @Test
    void teacherEndpointsNeedLogin() throws Exception {
        assertEquals(401, call("GET", "/api/teacher/quizzes", null, null).status());
        assertEquals(401, call("GET", "/api/teacher/quizzes", null, "not-a-real-token").status());
    }

    @Test
    void invalidInputReturns400WithDetails() throws Exception {
        String token = registerTeacher();
        ObjectNode body = mapper.createObjectNode().put("title", "x").put("sourceText", "too short").put("questionCount", 99);
        Response r = call("POST", "/api/teacher/quizzes/generate", body, token);
        assertEquals(400, r.status());
        assertEquals(3, r.body().get("details").size());
    }

    @Test
    void fullTeacherAndStudentFlow() throws Exception {
        String token = registerTeacher();

        // 1. generate (AI requested but not configured -> rule-based fallback)
        ObjectNode gen = mapper.createObjectNode().put("title", "Photosynthesis").put("sourceText", TEXT)
                .put("questionCount", 4).put("difficulty", "MEDIUM").put("mode", "AI");
        Response generated = call("POST", "/api/teacher/quizzes/generate", gen, token);
        assertEquals(201, generated.status());
        assertEquals("RULE_BASED", generated.body().at("/report/generatorUsed").asText());
        assertTrue(generated.body().at("/report/fallbackReason").asText().contains("not configured"));
        JsonNode quiz = generated.body().get("quiz");
        long quizId = quiz.get("id").asLong();
        assertEquals(4, quiz.get("questions").size());

        // 2. another teacher cannot see it
        assertEquals(404, call("GET", "/api/teacher/quizzes/" + quizId, null, registerTeacher()).status());

        // 3. a session cannot be opened before publishing
        assertEquals(400, call("POST", "/api/teacher/quizzes/" + quizId + "/sessions", null, token).status());
        assertEquals(200, call("POST", "/api/teacher/quizzes/" + quizId + "/publish", null, token).status());
        Response session = call("POST", "/api/teacher/quizzes/" + quizId + "/sessions",
                mapper.createObjectNode().put("closesInMinutes", 30), token);
        assertEquals(201, session.status());
        String code = session.body().get("accessCode").asText();
        long sessionId = session.body().get("id").asLong();

        // 4. the student view must not contain the correct answers
        Response publicQuiz = call("GET", "/api/public/sessions/" + code, null, null);
        assertEquals(200, publicQuiz.status());
        assertTrue(!publicQuiz.body().toString().contains("correctOption"));

        // 5. student answers everything correctly
        ArrayNode answers = mapper.createArrayNode();
        for (JsonNode q : quiz.get("questions")) {
            answers.addObject().put("questionId", q.get("id").asLong()).put("option", q.get("correctOption").asText());
        }
        ObjectNode submit = mapper.createObjectNode().put("studentName", "Anna").put("studentId", "70001");
        submit.set("answers", answers);
        Response result = call("POST", "/api/public/sessions/" + code + "/attempts", submit, null);
        assertEquals(201, result.status());
        assertEquals(4, result.body().get("score").asInt());

        // 6. the same student cannot submit twice
        assertEquals(409, call("POST", "/api/public/sessions/" + code + "/attempts", submit, null).status());

        // 7. a student who answers nothing gets 0
        ObjectNode empty = mapper.createObjectNode().put("studentName", "Bob").put("studentId", "70002");
        empty.set("answers", mapper.createArrayNode());
        assertEquals(0, call("POST", "/api/public/sessions/" + code + "/attempts", empty, null).body().get("score").asInt());

        // 8. statistics (SQL) see both attempts
        Response results = call("GET", "/api/teacher/sessions/" + sessionId + "/results", null, token);
        assertEquals(200, results.status());
        assertEquals(2, results.body().at("/stats/attempts").asInt());
        assertEquals(50.0, results.body().at("/stats/averagePercent").asDouble(), 0.01);
        assertEquals(4, results.body().at("/stats/questions").size());
        assertEquals(1, results.body().at("/stats/distribution/0/count").asInt()); // Bob, 0 %
        assertEquals(1, results.body().at("/stats/distribution/4/count").asInt()); // Anna, 100 %

        // 9. questions are locked after students answered
        ObjectNode newQuestion = mapper.createObjectNode().put("text", "Which gas do plants absorb?")
                .put("correctOption", "A");
        newQuestion.putArray("options").add("Carbon dioxide").add("Oxygen").add("Helium").add("Neon");
        assertEquals(409, call("POST", "/api/teacher/quizzes/" + quizId + "/questions", newQuestion, token).status());

        // 10. closed session cannot be joined
        assertEquals(200, call("POST", "/api/teacher/sessions/" + sessionId + "/close", null, token).status());
        assertEquals(410, call("GET", "/api/public/sessions/" + code, null, null).status());

        // 11. dashboard
        Response dashboard = call("GET", "/api/teacher/dashboard", null, token);
        assertEquals(2, dashboard.body().get("attempts").asInt());
    }

    @Test
    void teacherCanDeleteAttemptSoStudentCanRetry() throws Exception {
        String token = registerTeacher();
        ObjectNode gen = mapper.createObjectNode().put("title", "Retry test").put("sourceText", TEXT)
                .put("questionCount", 3).put("mode", "RULE_BASED");
        long quizId = call("POST", "/api/teacher/quizzes/generate", gen, token).body().at("/quiz/id").asLong();
        call("POST", "/api/teacher/quizzes/" + quizId + "/publish", null, token);
        Response session = call("POST", "/api/teacher/quizzes/" + quizId + "/sessions", null, token);
        String code = session.body().get("accessCode").asText();
        long sessionId = session.body().get("id").asLong();

        ObjectNode submit = mapper.createObjectNode().put("studentName", "Anna").put("studentId", "70001");
        submit.set("answers", mapper.createArrayNode());
        long attemptId = call("POST", "/api/public/sessions/" + code + "/attempts", submit, null).body()
                .get("attemptId").asLong();
        assertEquals(409, call("POST", "/api/public/sessions/" + code + "/attempts", submit, null).status());

        // another teacher cannot delete it
        assertEquals(404, call("DELETE", "/api/teacher/sessions/" + sessionId + "/attempts/" + attemptId, null,
                registerTeacher()).status());
        // the owner can
        assertEquals(204, call("DELETE", "/api/teacher/sessions/" + sessionId + "/attempts/" + attemptId, null,
                token).status());
        assertEquals(0, call("GET", "/api/teacher/sessions/" + sessionId + "/results", null, token)
                .body().at("/stats/attempts").asInt());
        // now the student can submit again
        assertEquals(201, call("POST", "/api/public/sessions/" + code + "/attempts", submit, null).status());
    }


    @Test
    void manualQuizCrud() throws Exception {
        String token = registerTeacher();
        Response created = call("POST", "/api/teacher/quizzes",
                mapper.createObjectNode().put("title", "Networks").put("difficulty", "EASY"), token);
        assertEquals(201, created.status());
        long id = created.body().get("id").asLong();

        ObjectNode q = mapper.createObjectNode().put("text", "Which OSI layer does IP belong to?").put("correctOption", "a")
                .put("explanation", "IP is layer 3.");
        q.putArray("options").add("Network").add("Transport").add("Session").add("Physical");
        Response withQuestion = call("POST", "/api/teacher/quizzes/" + id + "/questions", q, token);
        assertEquals(201, withQuestion.status());
        assertEquals("A", withQuestion.body().at("/questions/0/correctOption").asText());
        long questionId = withQuestion.body().at("/questions/0/id").asLong();

        q.put("correctOption", "B");
        assertEquals("B", call("PUT", "/api/teacher/quizzes/" + id + "/questions/" + questionId, q, token)
                .body().at("/questions/0/correctOption").asText());

        assertEquals(200, call("PUT", "/api/teacher/quizzes/" + id,
                mapper.createObjectNode().put("title", "Computer Networks"), token).status());
        assertEquals(1, call("GET", "/api/teacher/quizzes?search=computer", null, token).body().size());

        assertEquals(0, call("DELETE", "/api/teacher/quizzes/" + id + "/questions/" + questionId, null, token)
                .body().get("questions").size());
        assertEquals(204, call("DELETE", "/api/teacher/quizzes/" + id, null, token).status());
        assertEquals(404, call("GET", "/api/teacher/quizzes/" + id, null, token).status());
    }
}
