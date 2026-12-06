package pl.vistula.quizforge.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import pl.vistula.quizforge.common.ApiException;

/**
 * Protects /api/teacher/** and /api/auth/me|logout.
 * Reads "Authorization: Bearer <token>", checks it in the database and stores the teacher id
 * as a request attribute. Controllers read it with {@link CurrentTeacher}.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String TEACHER_ID = "teacherId";
    public static final String TOKEN = "authToken";

    private final AuthService auth;

    public AuthInterceptor(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        String token = (header != null && header.startsWith("Bearer ")) ? header.substring(7).trim() : null;
        Optional<Long> teacherId = auth.teacherIdForToken(token);
        if (teacherId.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Login required");
        }
        request.setAttribute(TEACHER_ID, teacherId.get());
        request.setAttribute(TOKEN, token);
        return true;
    }
}
