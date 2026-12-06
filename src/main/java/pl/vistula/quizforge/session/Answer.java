package pl.vistula.quizforge.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** The option a student chose for one question (null = not answered). */
@Entity
@Table(name = "answer")
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id")
    private Attempt attempt;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Column(name = "chosen_option")
    private String chosenOption;

    @Column(nullable = false)
    private boolean correct;

    protected Answer() {
    }

    Answer(Attempt attempt, Long questionId, String chosenOption, boolean correct) {
        this.attempt = attempt;
        this.questionId = questionId;
        this.chosenOption = chosenOption;
        this.correct = correct;
    }

    public Long getId() { return id; }
    public Long getQuestionId() { return questionId; }
    public String getChosenOption() { return chosenOption; }
    public boolean isCorrect() { return correct; }
}
