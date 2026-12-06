package pl.vistula.quizforge.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A login token ("Bearer" token). Stored in the database so logins survive a restart. */
@Entity
@Table(name = "auth_token")
public class AuthToken {

    @Id
    private String token;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected AuthToken() {
    }

    public AuthToken(String token, Long teacherId, Instant expiresAt) {
        this.token = token;
        this.teacherId = teacherId;
        this.createdAt = Instant.now();
        this.expiresAt = expiresAt;
    }

    public String getToken() { return token; }
    public Long getTeacherId() { return teacherId; }
    public Instant getExpiresAt() { return expiresAt; }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
