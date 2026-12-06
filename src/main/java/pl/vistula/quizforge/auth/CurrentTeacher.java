package pl.vistula.quizforge.auth;

import jakarta.servlet.http.HttpServletRequest;

/** Helper to read the logged-in teacher id set by {@link AuthInterceptor}. */
public final class CurrentTeacher {

    private CurrentTeacher() {
    }

    public static Long id(HttpServletRequest request) {
        return (Long) request.getAttribute(AuthInterceptor.TEACHER_ID);
    }
}
