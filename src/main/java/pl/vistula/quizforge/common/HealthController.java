package pl.vistula.quizforge.common;

import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.generator.LlmQuizGenerator;

/** Health check used by Render and by the README "is it alive?" link. */
@RestController
public class HealthController {

    private final JdbcTemplate jdbc;
    private final LlmQuizGenerator llm;

    public HealthController(JdbcTemplate jdbc, LlmQuizGenerator llm) {
        this.jdbc = jdbc;
        this.llm = llm;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Integer one = jdbc.queryForObject("SELECT 1", Integer.class);
        return Map.of(
                "status", "UP",
                "database", one != null && one == 1 ? "UP" : "DOWN",
                "aiGenerator", llm.isConfigured() ? "CONFIGURED (" + llm.modelName() + ")" : "NOT CONFIGURED (rule-based only)");
    }
}
