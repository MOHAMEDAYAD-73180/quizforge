package pl.vistula.quizforge.stats;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.auth.CurrentTeacher;
import pl.vistula.quizforge.stats.StatsDtos.Dashboard;

@RestController
public class DashboardController {

    private final StatsRepository stats;

    public DashboardController(StatsRepository stats) {
        this.stats = stats;
    }

    @GetMapping("/api/teacher/dashboard")
    public Dashboard dashboard(HttpServletRequest http) {
        return stats.dashboard(CurrentTeacher.id(http));
    }
}
