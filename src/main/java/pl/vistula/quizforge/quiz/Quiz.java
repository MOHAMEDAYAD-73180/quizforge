package pl.vistula.quizforge.quiz;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quiz")
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "source_text")
    private String sourceText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuizStatus status = QuizStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GeneratorType generator;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Questions are saved/deleted together with the quiz. */
    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Question> questions = new ArrayList<>();

    protected Quiz() {
    }

    public Quiz(Long teacherId, String title, String description, String sourceText,
                Difficulty difficulty, GeneratorType generator) {
        this.teacherId = teacherId;
        this.title = title;
        this.description = description;
        this.sourceText = sourceText;
        this.difficulty = difficulty;
        this.generator = generator;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void addQuestion(Question q) {
        q.setQuiz(this);
        q.setSortOrder(questions.size() + 1);
        questions.add(q);
        touch();
    }

    public void removeQuestion(Question q) {
        questions.remove(q);
        // keep numbering 1..n without gaps
        for (int i = 0; i < questions.size(); i++) {
            questions.get(i).setSortOrder(i + 1);
        }
        touch();
    }

    public void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getTeacherId() { return teacherId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSourceText() { return sourceText; }
    public Difficulty getDifficulty() { return difficulty; }
    public void setDifficulty(Difficulty difficulty) { this.difficulty = difficulty; }
    public QuizStatus getStatus() { return status; }
    public void setStatus(QuizStatus status) { this.status = status; }
    public GeneratorType getGenerator() { return generator; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Question> getQuestions() { return questions; }
}
