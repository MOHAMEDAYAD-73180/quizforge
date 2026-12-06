package pl.vistula.quizforge.generator;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.auth.CurrentTeacher;
import pl.vistula.quizforge.generator.GenerationDtos.GenerateRequest;
import pl.vistula.quizforge.generator.GenerationDtos.GenerateResponse;

@RestController
public class GenerationController {

    private final QuizGenerationService service;

    public GenerationController(QuizGenerationService service) {
        this.service = service;
    }

    @PostMapping("/api/teacher/quizzes/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public GenerateResponse generate(@RequestBody GenerateRequest req, HttpServletRequest http) {
        return service.generate(CurrentTeacher.id(http), req);
    }
}
