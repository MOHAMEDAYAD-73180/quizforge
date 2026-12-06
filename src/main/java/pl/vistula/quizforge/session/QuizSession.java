package pl.vistula.quizforge.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import pl.vistula.quizforge.quiz.Quiz;

/** One run of a quiz for a class. Students join it with the access code. */
@Entity
@Table(name = "quiz_session")
public class QuizSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    @Column(name = "access_code", nullable = false, unique = true)
    private String accessCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status = SessionStatus.OPEN;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Optional automatic closing time. */
    @Column(name = "closes_at")
    private Instant closesAt;

    protected QuizSession() {
    }

    public QuizSession(Quiz quiz, String accessCode, Instant closesAt) {
        this.quiz = quiz;
        this.accessCode = accessCode;
        this.closesAt = closesAt;
        this.createdAt = Instant.now();
    }

    /** Open = not closed by the teacher and the closing time (if any) has not passed. */
    public boolean isOpenNow() {
        return status == SessionStatus.OPEN && (closesAt == null || Instant.now().isBefore(closesAt));
    }

    public void close() {
        this.status = SessionStatus.CLOSED;
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public String getAccessCode() { return accessCode; }
    public SessionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getClosesAt() { return closesAt; }
}
