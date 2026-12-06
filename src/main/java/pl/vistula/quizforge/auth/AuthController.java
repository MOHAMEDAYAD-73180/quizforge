package pl.vistula.quizforge.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.quizforge.auth.AuthDtos.AuthResponse;
import pl.vistula.quizforge.auth.AuthDtos.LoginRequest;
import pl.vistula.quizforge.auth.AuthDtos.RegisterRequest;
import pl.vistula.quizforge.auth.AuthDtos.TeacherDto;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** Protected by AuthInterceptor. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        auth.logout((String) request.getAttribute(AuthInterceptor.TOKEN));
    }

    /** Protected by AuthInterceptor. */
    @GetMapping("/me")
    public TeacherDto me(HttpServletRequest request) {
        return auth.me(CurrentTeacher.id(request));
    }
}
