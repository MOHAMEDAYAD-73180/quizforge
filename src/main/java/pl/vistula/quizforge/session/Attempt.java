package pl.vistula.quizforge.session;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One student's submitted answers for one session. */
@Entity
@Table(name = "attempt")
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private QuizSession session;

    @Column(name = "student_name", nullable = false)
    private String studentName;

    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(nullable = false)
    private int score;

    @Column(name = "max_score", nullable = false)
    private int maxScore;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Answer> answers = new ArrayList<>();

    protected Attempt() {
    }

    public Attempt(QuizSession session, String studentName, String studentId) {
        this.session = session;
        this.studentName = studentName;
        this.studentId = studentId;
        this.submittedAt = Instant.now();
    }

    public void addAnswer(Long questionId, String chosenOption, boolean correct) {
        answers.add(new Answer(this, questionId, chosenOption, correct));
        maxScore++;
        if (correct) {
            score++;
        }
    }

    public Long getId() { return id; }
    public QuizSession getSession() { return session; }
    public String getStudentName() { return studentName; }
    public String getStudentId() { return studentId; }
    public int getScore() { return score; }
    public int getMaxScore() { return maxScore; }
    public Instant getSubmittedAt() { return submittedAt; }
    public List<Answer> getAnswers() { return answers; }
}
