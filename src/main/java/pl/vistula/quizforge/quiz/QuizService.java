package pl.vistula.quizforge.quiz;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.quizforge.common.ApiException;
import pl.vistula.quizforge.common.Validator;
import pl.vistula.quizforge.generator.DuplicateDetector;
import pl.vistula.quizforge.generator.GeneratedQuestion;
import pl.vistula.quizforge.generator.GeneratedQuestionValidator;
import pl.vistula.quizforge.quiz.QuizDtos.QualityReport;
import pl.vistula.quizforge.quiz.QuizDtos.QuestionRequest;
import pl.vistula.quizforge.quiz.QuizDtos.QuizDto;
import pl.vistula.quizforge.quiz.QuizDtos.QuizRequest;
import pl.vistula.quizforge.quiz.QuizDtos.QuizSummaryDto;
import pl.vistula.quizforge.session.AttemptRepository;
import pl.vistula.quizforge.session.QuizSessionRepository;
import pl.vistula.quizforge.session.SessionStatus;

/**
 * Business rules for quizzes and questions:
 * - a teacher sees and changes only their own quizzes (other quizzes return 404),
 * - questions cannot be changed once students have answered the quiz (results would become wrong),
 * - only a quiz with at least one question can be published.
 */
@Service
public class QuizService {

    private static final List<String> LETTERS = List.of("A", "B", "C", "D");

    private final QuizRepository quizzes;
    private final AttemptRepository attempts;
    private final QuizSessionRepository sessions;

    public QuizService(QuizRepository quizzes, AttemptRepository attempts, QuizSessionRepository sessions) {
        this.quizzes = quizzes;
        this.attempts = attempts;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public List<QuizSummaryDto> list(Long teacherId, QuizStatus status, String search) {
        String s = Validator.clean(search);
        return quizzes.findByTeacherIdOrderByUpdatedAtDesc(teacherId).stream()
                .filter(q -> status == null || q.getStatus() == status)
                .filter(q -> s == null || q.getTitle().toLowerCase(Locale.ROOT).contains(s.toLowerCase(Locale.ROOT)))
                .map(QuizSummaryDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public QuizDto get(Long teacherId, Long quizId) {
        return toDto(find(teacherId, quizId));
    }

    @Transactional
    public QuizDto create(Long teacherId, QuizRequest req) {
        validate(req);
        Quiz quiz = new Quiz(teacherId, req.title().trim(), Validator.clean(req.description()), null,
                req.difficulty() == null ? Difficulty.MEDIUM : req.difficulty(), GeneratorType.MANUAL);
        return toDto(quizzes.save(quiz));
    }

    @Transactional
    public QuizDto update(Long teacherId, Long quizId, QuizRequest req) {
        validate(req);
        Quiz quiz = find(teacherId, quizId);
        quiz.setTitle(req.title().trim());
        quiz.setDescription(Validator.clean(req.description()));
        if (req.difficulty() != null) {
            quiz.setDifficulty(req.difficulty());
        }
        quiz.touch();
        return toDto(quiz);
    }

    @Transactional
    public void delete(Long teacherId, Long quizId) {
        quizzes.delete(find(teacherId, quizId));
    }

    @Transactional
    public QuizDto publish(Long teacherId, Long quizId) {
        Quiz quiz = find(teacherId, quizId);
        if (quiz.getQuestions().isEmpty()) {
            throw ApiException.badRequest("Add at least one question before publishing");
        }
        quiz.setStatus(QuizStatus.PUBLISHED);
        quiz.touch();
        return toDto(quiz);
    }

    @Transactional
    public QuizDto unpublish(Long teacherId, Long quizId) {
        Quiz quiz = find(teacherId, quizId);
        if (sessions.existsByQuizIdAndStatus(quizId, SessionStatus.OPEN)) {
            throw ApiException.conflict("Close the open sessions of this quiz first");
        }
        quiz.setStatus(QuizStatus.DRAFT);
        quiz.touch();
        return toDto(quiz);
    }

    /** Copies a quiz (as a new DRAFT), e.g. to change a quiz that is locked by student answers. */
    @Transactional
    public QuizDto copy(Long teacherId, Long quizId) {
        Quiz original = find(teacherId, quizId);
        Quiz copy = new Quiz(teacherId, truncate("Copy of " + original.getTitle(), 150), original.getDescription(),
                original.getSourceText(), original.getDifficulty(), original.getGenerator());
        for (Question q : original.getQuestions()) {
            copy.addQuestion(new Question(q.getText(), q.getOptions(), q.getCorrectOption(), q.getExplanation()));
        }
        return toDto(quizzes.save(copy));
    }

    @Transactional
    public QuizDto addQuestion(Long teacherId, Long quizId, QuestionRequest req) {
        validate(req);
        Quiz quiz = find(teacherId, quizId);
        ensureEditable(quiz);
        quiz.addQuestion(new Question(req.text().trim(), trimmed(req.options()), req.correctOption().trim().toUpperCase(),
                Validator.clean(req.explanation())));
        quizzes.saveAndFlush(quiz); // flush so the new question gets its id
        return toDto(quiz);
    }

    @Transactional
    public QuizDto updateQuestion(Long teacherId, Long quizId, Long questionId, QuestionRequest req) {
        validate(req);
        Quiz quiz = find(teacherId, quizId);
        ensureEditable(quiz);
        Question question = findQuestion(quiz, questionId);
        question.update(req.text().trim(), trimmed(req.options()), req.correctOption().trim().toUpperCase(),
                Validator.clean(req.explanation()));
        quiz.touch();
        return toDto(quiz);
    }

    @Transactional
    public QuizDto deleteQuestion(Long teacherId, Long quizId, Long questionId) {
        Quiz quiz = find(teacherId, quizId);
        ensureEditable(quiz);
        quiz.removeQuestion(findQuestion(quiz, questionId));
        if (quiz.getQuestions().isEmpty() && quiz.getStatus() == QuizStatus.PUBLISHED) {
            quiz.setStatus(QuizStatus.DRAFT);
        }
        return toDto(quiz);
    }

    /** Quality check: near-duplicate questions and other problems a teacher should look at. */
    @Transactional(readOnly = true)
    public QualityReport quality(Long teacherId, Long quizId) {
        Quiz quiz = find(teacherId, quizId);
        List<Question> qs = quiz.getQuestions();
        List<String> warnings = new ArrayList<>();
        if (qs.size() < 3) {
            warnings.add("The quiz has fewer than 3 questions");
        }
        int[] correctCount = new int[4];
        for (Question q : qs) {
            correctCount[LETTERS.indexOf(q.getCorrectOption())]++;
            if (q.getExplanation() == null) {
                warnings.add("Question " + q.getSortOrder() + " has no explanation for students");
            }
            for (String o : q.getOptions()) {
                if (q.getText().toLowerCase(Locale.ROOT).contains(o.toLowerCase(Locale.ROOT)) && o.length() > 3) {
                    warnings.add("Question " + q.getSortOrder() + ": option \"" + o + "\" appears in the question text");
                }
            }
        }
        // if (almost) every correct answer has the same letter, students can guess the pattern
        for (int i = 0; i < 4; i++) {
            if (qs.size() >= 4 && correctCount[i] * 4 >= qs.size() * 3) {
                warnings.add("Option " + LETTERS.get(i) + " is the correct answer in " + correctCount[i] + " of "
                        + qs.size() + " questions");
            }
        }
        List<String> duplicates = DuplicateDetector.duplicatePairs(qs.stream().map(Question::getText).toList());
        return new QualityReport(qs.size(), duplicates, warnings);
    }

    // ---------- helpers ----------

    Quiz find(Long teacherId, Long quizId) {
        return quizzes.findByIdAndTeacherId(quizId, teacherId).orElseThrow(() -> ApiException.notFound("Quiz"));
    }

    private Question findQuestion(Quiz quiz, Long questionId) {
        return quiz.getQuestions().stream().filter(q -> q.getId().equals(questionId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Question"));
    }

    private void ensureEditable(Quiz quiz) {
        if (attempts.countBySessionQuizId(quiz.getId()) > 0) {
            throw ApiException.conflict("Students have already answered this quiz, so its questions are locked. "
                    + "Make a copy to change them.");
        }
    }

    private QuizDto toDto(Quiz quiz) {
        boolean locked = quiz.getId() != null && attempts.countBySessionQuizId(quiz.getId()) > 0;
        return QuizDto.from(quiz, locked);
    }

    private static void validate(QuizRequest req) {
        new Validator()
                .required("title", req.title(), 3, 150)
                .optional("description", req.description(), 1000)
                .throwIfInvalid();
    }

    private static void validate(QuestionRequest req) {
        Validator v = new Validator()
                .required("text", req.text(), 10, 500)
                .optional("explanation", req.explanation(), 1000)
                .check(req.correctOption() != null && LETTERS.contains(req.correctOption().trim().toUpperCase()),
                        "correctOption must be A, B, C or D");
        if (v.isValid()) {
            int index = LETTERS.indexOf(req.correctOption().trim().toUpperCase());
            String problem = GeneratedQuestionValidator.problemOf(
                    new GeneratedQuestion(req.text(), req.options(), index, req.explanation()));
            v.check(problem == null, problem);
        }
        v.throwIfInvalid();
    }

    private static List<String> trimmed(List<String> options) {
        return options.stream().map(String::trim).toList();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
