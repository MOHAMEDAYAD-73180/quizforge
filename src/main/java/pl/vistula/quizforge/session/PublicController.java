package pl.vistula.quizforge.session;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.session.SessionDtos.AttemptResult;
import pl.vistula.quizforge.session.SessionDtos.PublicQuiz;
import pl.vistula.quizforge.session.SessionDtos.SubmitRequest;

/** Student endpoints. No login: the access code is the key. */
@RestController
@RequestMapping("/api/public/sessions")
public class PublicController {

    private final SessionService service;

    public PublicController(SessionService service) {
        this.service = service;
    }

    @GetMapping("/{code}")
    public PublicQuiz join(@PathVariable String code) {
        return service.join(code);
    }

    @PostMapping("/{code}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResult submit(@PathVariable String code, @RequestBody SubmitRequest req) {
        return service.submit(code, req);
    }
}
