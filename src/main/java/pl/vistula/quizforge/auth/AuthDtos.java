package pl.vistula.quizforge.auth;

/** Request and response bodies for /api/auth. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(String email, String displayName, String password) {
    }

    public record LoginRequest(String email, String password) {
    }

    public record TeacherDto(Long id, String email, String displayName) {
        static TeacherDto from(Teacher t) {
            return new TeacherDto(t.getId(), t.getEmail(), t.getDisplayName());
        }
    }

    public record AuthResponse(String token, TeacherDto teacher) {
    }
}
