package pl.vistula.quizforge.quiz;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.auth.CurrentTeacher;
import pl.vistula.quizforge.quiz.QuizDtos.QualityReport;
import pl.vistula.quizforge.quiz.QuizDtos.QuestionRequest;
import pl.vistula.quizforge.quiz.QuizDtos.QuizDto;
import pl.vistula.quizforge.quiz.QuizDtos.QuizRequest;
import pl.vistula.quizforge.quiz.QuizDtos.QuizSummaryDto;

/** CRUD for quizzes and their questions. Every endpoint requires a teacher login. */
@RestController
@RequestMapping("/api/teacher/quizzes")
public class QuizController {

    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping
    public List<QuizSummaryDto> list(@RequestParam(required = false) QuizStatus status,
                                     @RequestParam(required = false) String search,
                                     HttpServletRequest http) {
        return service.list(CurrentTeacher.id(http), status, search);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDto create(@RequestBody QuizRequest req, HttpServletRequest http) {
        return service.create(CurrentTeacher.id(http), req);
    }

    @GetMapping("/{id}")
    public QuizDto get(@PathVariable Long id, HttpServletRequest http) {
        return service.get(CurrentTeacher.id(http), id);
    }

    @PutMapping("/{id}")
    public QuizDto update(@PathVariable Long id, @RequestBody QuizRequest req, HttpServletRequest http) {
        return service.update(CurrentTeacher.id(http), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, HttpServletRequest http) {
        service.delete(CurrentTeacher.id(http), id);
    }

    @PostMapping("/{id}/publish")
    public QuizDto publish(@PathVariable Long id, HttpServletRequest http) {
        return service.publish(CurrentTeacher.id(http), id);
    }

    @PostMapping("/{id}/unpublish")
    public QuizDto unpublish(@PathVariable Long id, HttpServletRequest http) {
        return service.unpublish(CurrentTeacher.id(http), id);
    }

    @PostMapping("/{id}/copy")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDto copy(@PathVariable Long id, HttpServletRequest http) {
        return service.copy(CurrentTeacher.id(http), id);
    }

    @GetMapping("/{id}/quality")
    public QualityReport quality(@PathVariable Long id, HttpServletRequest http) {
        return service.quality(CurrentTeacher.id(http), id);
    }

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDto addQuestion(@PathVariable Long id, @RequestBody QuestionRequest req, HttpServletRequest http) {
        return service.addQuestion(CurrentTeacher.id(http), id, req);
    }

    @PutMapping("/{id}/questions/{questionId}")
    public QuizDto updateQuestion(@PathVariable Long id, @PathVariable Long questionId,
                                  @RequestBody QuestionRequest req, HttpServletRequest http) {
        return service.updateQuestion(CurrentTeacher.id(http), id, questionId, req);
    }

    @DeleteMapping("/{id}/questions/{questionId}")
    public QuizDto deleteQuestion(@PathVariable Long id, @PathVariable Long questionId, HttpServletRequest http) {
        return service.deleteQuestion(CurrentTeacher.id(http), id, questionId);
    }
}
