package pl.vistula.quizforge.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.quizforge.auth.AuthDtos.AuthResponse;
import pl.vistula.quizforge.auth.AuthDtos.LoginRequest;
import pl.vistula.quizforge.auth.AuthDtos.RegisterRequest;
import pl.vistula.quizforge.auth.AuthDtos.TeacherDto;
import pl.vistula.quizforge.common.ApiException;
import pl.vistula.quizforge.common.Validator;

@Service
public class AuthService {

    private final TeacherRepository teachers;
    private final AuthTokenRepository tokens;
    private final PasswordHasher hasher;
    private final LoginThrottle throttle;
    private final Duration tokenLifetime;
    private final SecureRandom random = new SecureRandom();

    public AuthService(TeacherRepository teachers, AuthTokenRepository tokens, PasswordHasher hasher,
                       LoginThrottle throttle, @Value("${app.auth.token-days:7}") int tokenDays) {
        this.teachers = teachers;
        this.tokens = tokens;
        this.hasher = hasher;
        this.throttle = throttle;
        this.tokenLifetime = Duration.ofDays(tokenDays);
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        new Validator()
                .email("email", req.email())
                .required("displayName", req.displayName(), 2, 80)
                .required("password", req.password(), 8, 100)
                .throwIfInvalid();
        String email = req.email().trim().toLowerCase();
        if (teachers.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this e-mail already exists");
        }
        Teacher teacher = teachers.save(new Teacher(email, req.displayName().trim(), hasher.hash(req.password())));
        return new AuthResponse(newToken(teacher.getId()), TeacherDto.from(teacher));
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        new Validator().email("email", req.email()).required("password", req.password(), 1, 100).throwIfInvalid();
        String email = req.email().trim().toLowerCase();
        if (throttle.isLocked(email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed logins. Try again in a few minutes.");
        }
        Optional<Teacher> teacher = teachers.findByEmailIgnoreCase(email);
        if (teacher.isEmpty() || !hasher.matches(req.password(), teacher.get().getPasswordHash())) {
            throttle.recordFailure(email);
            // same message for "no such user" and "wrong password", so accounts cannot be guessed
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong e-mail or password");
        }
        throttle.recordSuccess(email);
        tokens.deleteExpired(Instant.now());
        return new AuthResponse(newToken(teacher.get().getId()), TeacherDto.from(teacher.get()));
    }

    @Transactional
    public void logout(String token) {
        tokens.deleteById(token);
    }

    /** Returns the teacher id for a valid token, or empty if the token is unknown or expired. */
    @Transactional(readOnly = true)
    public Optional<Long> teacherIdForToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return tokens.findById(token).filter(t -> !t.isExpired()).map(AuthToken::getTeacherId);
    }

    @Transactional(readOnly = true)
    public TeacherDto me(Long teacherId) {
        return teachers.findById(teacherId).map(TeacherDto::from).orElseThrow(() -> ApiException.notFound("Teacher"));
    }

    private String newToken(Long teacherId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        tokens.save(new AuthToken(token, teacherId, Instant.now().plus(tokenLifetime)));
        return token;
    }
}
