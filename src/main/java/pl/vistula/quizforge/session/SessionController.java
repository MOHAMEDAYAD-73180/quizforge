package pl.vistula.quizforge.session;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.auth.CurrentTeacher;
import pl.vistula.quizforge.session.SessionDtos.AttemptResult;
import pl.vistula.quizforge.session.SessionDtos.CreateSessionRequest;
import pl.vistula.quizforge.session.SessionDtos.SessionDto;
import pl.vistula.quizforge.session.SessionDtos.SessionResults;

/** Teacher endpoints for sessions and results. */
@RestController
@RequestMapping("/api/teacher")
public class SessionController {

    private final SessionService service;
    private final CsvExporter csv;

    public SessionController(SessionService service, CsvExporter csv) {
        this.service = service;
        this.csv = csv;
    }

    @PostMapping("/quizzes/{quizId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionDto open(@PathVariable Long quizId, @RequestBody(required = false) CreateSessionRequest req,
                           HttpServletRequest http) {
        return service.open(CurrentTeacher.id(http), quizId, req);
    }

    @GetMapping("/sessions")
    public List<SessionDto> list(HttpServletRequest http) {
        return service.list(CurrentTeacher.id(http));
    }

    @PostMapping("/sessions/{id}/close")
    public SessionDto close(@PathVariable Long id, HttpServletRequest http) {
        return service.close(CurrentTeacher.id(http), id);
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, HttpServletRequest http) {
        service.delete(CurrentTeacher.id(http), id);
    }

    @GetMapping("/sessions/{id}/results")
    public SessionResults results(@PathVariable Long id, HttpServletRequest http) {
        return service.results(CurrentTeacher.id(http), id);
    }

    @GetMapping("/sessions/{id}/attempts/{attemptId}")
    public AttemptResult attempt(@PathVariable Long id, @PathVariable Long attemptId, HttpServletRequest http) {
        return service.attempt(CurrentTeacher.id(http), id, attemptId);
    }

    @DeleteMapping("/sessions/{id}/attempts/{attemptId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAttempt(@PathVariable Long id, @PathVariable Long attemptId, HttpServletRequest http) {
        service.deleteAttempt(CurrentTeacher.id(http), id, attemptId);
    }

    @GetMapping("/sessions/{id}/results.csv")
    public ResponseEntity<byte[]> resultsCsv(@PathVariable Long id, HttpServletRequest http) {
        SessionResults results = service.results(CurrentTeacher.id(http), id);
        byte[] body = csv.export(results).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"results-" + results.session().accessCode() + ".csv\"")
                .body(body);
    }
}
