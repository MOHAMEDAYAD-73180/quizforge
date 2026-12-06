package pl.vistula.quizforge.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.List;

/** A multiple-choice question with exactly four options (A-D) and one correct option. */
@Entity
@Table(name = "question")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "question_text", nullable = false)
    private String text;

    @Column(name = "option_a", nullable = false)
    private String optionA;
    @Column(name = "option_b", nullable = false)
    private String optionB;
    @Column(name = "option_c", nullable = false)
    private String optionC;
    @Column(name = "option_d", nullable = false)
    private String optionD;

    /** "A", "B", "C" or "D". */
    @Column(name = "correct_option", nullable = false)
    private String correctOption;

    private String explanation;

    protected Question() {
    }

    public Question(String text, List<String> options, String correctOption, String explanation) {
        update(text, options, correctOption, explanation);
    }

    public final void update(String text, List<String> options, String correctOption, String explanation) {
        this.text = text;
        this.optionA = options.get(0);
        this.optionB = options.get(1);
        this.optionC = options.get(2);
        this.optionD = options.get(3);
        this.correctOption = correctOption;
        this.explanation = explanation;
    }

    public List<String> getOptions() {
        return List.of(optionA, optionB, optionC, optionD);
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    void setQuiz(Quiz quiz) { this.quiz = quiz; }
    public int getSortOrder() { return sortOrder; }
    void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public String getText() { return text; }
    public String getCorrectOption() { return correctOption; }
    public String getExplanation() { return explanation; }
}
