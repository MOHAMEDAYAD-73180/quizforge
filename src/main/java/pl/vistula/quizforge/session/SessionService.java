package pl.vistula.quizforge.session;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.quizforge.common.ApiException;
import pl.vistula.quizforge.common.Validator;
import pl.vistula.quizforge.quiz.Question;
import pl.vistula.quizforge.quiz.Quiz;
import pl.vistula.quizforge.quiz.QuizRepository;
import pl.vistula.quizforge.quiz.QuizStatus;
import pl.vistula.quizforge.session.SessionDtos.AnswerRequest;
import pl.vistula.quizforge.session.SessionDtos.AttemptResult;
import pl.vistula.quizforge.session.SessionDtos.AttemptRow;
import pl.vistula.quizforge.session.SessionDtos.CreateSessionRequest;
import pl.vistula.quizforge.session.SessionDtos.PublicQuestion;
import pl.vistula.quizforge.session.SessionDtos.PublicQuiz;
import pl.vistula.quizforge.session.SessionDtos.QuestionResult;
import pl.vistula.quizforge.session.SessionDtos.SessionDto;
import pl.vistula.quizforge.session.SessionDtos.SessionResults;
import pl.vistula.quizforge.session.SessionDtos.SubmitRequest;
import pl.vistula.quizforge.stats.StatsRepository;

/**
 * Sessions (teacher side) and attempts (student side).
 * Scoring is done on the server: the browser only sends the chosen options, never a score.
 */
@Service
public class SessionService {

    private final QuizSessionRepository sessions;
    private final AttemptRepository attempts;
    private final QuizRepository quizzes;
    private final AccessCodeGenerator codes;
    private final StatsRepository stats;

    public SessionService(QuizSessionRepository sessions, AttemptRepository attempts, QuizRepository quizzes,
                          AccessCodeGenerator codes, StatsRepository stats) {
        this.sessions = sessions;
        this.attempts = attempts;
        this.quizzes = quizzes;
        this.codes = codes;
        this.stats = stats;
    }

    // ================= teacher =================

    @Transactional
    public SessionDto open(Long teacherId, Long quizId, CreateSessionRequest req) {
        Quiz quiz = quizzes.findByIdAndTeacherId(quizId, teacherId).orElseThrow(() -> ApiException.notFound("Quiz"));
        if (quiz.getStatus() != QuizStatus.PUBLISHED) {
            throw ApiException.badRequest("Publish the quiz before opening a session");
        }
        Integer minutes = req == null ? null : req.closesInMinutes();
        if (minutes != null) {
            new Validator().range("closesInMinutes", minutes, 1, 60 * 24 * 30).throwIfInvalid();
        }
        String code;
        do {
            code = codes.next();
        } while (sessions.existsByAccessCode(code));
        Instant closesAt = minutes == null ? null : Instant.now().plus(Duration.ofMinutes(minutes));
        return SessionDto.from(sessions.save(new QuizSession(quiz, code, closesAt)));
    }

    @Transactional(readOnly = true)
    public List<SessionDto> list(Long teacherId) {
        return sessions.findByQuizTeacherIdOrderByCreatedAtDesc(teacherId).stream().map(SessionDto::from).toList();
    }

    @Transactional
    public SessionDto close(Long teacherId, Long sessionId) {
        QuizSession s = find(teacherId, sessionId);
        s.close();
        return SessionDto.from(s);
    }

    @Transactional
    public void delete(Long teacherId, Long sessionId) {
        sessions.delete(find(teacherId, sessionId));
    }

    @Transactional(readOnly = true)
    public SessionResults results(Long teacherId, Long sessionId) {
        QuizSession s = find(teacherId, sessionId);
        List<AttemptRow> rows = attempts.findBySessionIdOrderByScoreDescSubmittedAtAsc(s.getId()).stream()
                .map(a -> new AttemptRow(a.getId(), a.getStudentName(), a.getStudentId(), a.getScore(),
                        a.getMaxScore(), percent(a.getScore(), a.getMaxScore()), a.getSubmittedAt()))
                .toList();
        return new SessionResults(SessionDto.from(s), stats.sessionStats(s.getId(), s.getQuiz().getId()), rows);
    }

    /** One student's answers, for the teacher's detail view. */
    @Transactional(readOnly = true)
    public AttemptResult attempt(Long teacherId, Long sessionId, Long attemptId) {
        QuizSession s = find(teacherId, sessionId);
        Attempt a = attempts.findById(attemptId)
                .filter(x -> x.getSession().getId().equals(s.getId()))
                .orElseThrow(() -> ApiException.notFound("Attempt"));
        return toResult(a, s.getQuiz());
    }

    /** Deletes one student's attempt (e.g. submitted by mistake), so the student can take the quiz again. */
    @Transactional
    public void deleteAttempt(Long teacherId, Long sessionId, Long attemptId) {
        QuizSession s = find(teacherId, sessionId);
        Attempt a = attempts.findById(attemptId)
                .filter(x -> x.getSession().getId().equals(s.getId()))
                .orElseThrow(() -> ApiException.notFound("Attempt"));
        attempts.delete(a);
    }

    private QuizSession find(Long teacherId, Long sessionId) {
        return sessions.findByIdAndQuizTeacherId(sessionId, teacherId)
                .orElseThrow(() -> ApiException.notFound("Session"));
    }

    // ================= student =================

    @Transactional(readOnly = true)
    public PublicQuiz join(String accessCode) {
        QuizSession s = findOpen(accessCode);
        Quiz q = s.getQuiz();
        List<PublicQuestion> questions = q.getQuestions().stream()
                .map(x -> new PublicQuestion(x.getId(), x.getSortOrder(), x.getText(), x.getOptions()))
                .toList();
        return new PublicQuiz(s.getAccessCode(), q.getTitle(), q.getDescription(), q.getDifficulty().name(),
                s.getClosesAt(), questions);
    }

    @Transactional
    public AttemptResult submit(String accessCode, SubmitRequest req) {
        QuizSession s = findOpen(accessCode);
        new Validator()
                .required("studentName", req.studentName(), 2, 80)
                .matches("studentId", req.studentId(), "[A-Za-z0-9-]{3,20}",
                        "must be 3-20 letters, digits or '-'")
                .check(req.answers() != null, "answers are required")
                .throwIfInvalid();
        String studentId = req.studentId().trim();
        if (attempts.existsBySessionIdAndStudentIdIgnoreCase(s.getId(), studentId)) {
            throw ApiException.conflict("This student ID has already submitted this quiz");
        }

        Map<Long, String> chosen = new HashMap<>();
        for (AnswerRequest a : req.answers()) {
            if (a == null || a.questionId() == null) {
                continue;
            }
            String option = a.option() == null ? null : a.option().trim().toUpperCase(Locale.ROOT);
            if (option != null && !option.matches("[ABCD]")) {
                throw ApiException.badRequest("option must be A, B, C or D");
            }
            chosen.put(a.questionId(), option);
        }
        Quiz quiz = s.getQuiz();
        for (Long questionId : chosen.keySet()) {
            boolean known = quiz.getQuestions().stream().anyMatch(q -> q.getId().equals(questionId));
            if (!known) {
                throw ApiException.badRequest("Question " + questionId + " is not part of this quiz");
            }
        }

        Attempt attempt = new Attempt(s, req.studentName().trim(), studentId);
        for (Question q : quiz.getQuestions()) {
            String option = chosen.get(q.getId());
            attempt.addAnswer(q.getId(), option, q.getCorrectOption().equals(option));
        }
        attempts.save(attempt);
        return toResult(attempt, quiz);
    }

    private QuizSession findOpen(String accessCode) {
        String code = accessCode == null ? "" : accessCode.trim().toUpperCase(Locale.ROOT);
        QuizSession s = sessions.findByAccessCode(code).orElseThrow(() -> ApiException.notFound("Session"));
        if (!s.isOpenNow()) {
            throw new ApiException(HttpStatus.GONE, "This session is closed");
        }
        return s;
    }

    private AttemptResult toResult(Attempt a, Quiz quiz) {
        Map<Long, Answer> byQuestion = new HashMap<>();
        a.getAnswers().forEach(x -> byQuestion.put(x.getQuestionId(), x));
        List<QuestionResult> questions = quiz.getQuestions().stream().map(q -> {
            Answer ans = byQuestion.get(q.getId());
            return new QuestionResult(q.getId(), q.getSortOrder(), q.getText(), q.getOptions(),
                    ans == null ? null : ans.getChosenOption(), q.getCorrectOption(),
                    ans != null && ans.isCorrect(), q.getExplanation());
        }).toList();
        return new AttemptResult(a.getId(), a.getStudentName(), a.getStudentId(), a.getScore(), a.getMaxScore(),
                percent(a.getScore(), a.getMaxScore()), a.getSubmittedAt(), questions);
    }

    static double percent(int score, int max) {
        return max == 0 ? 0 : Math.round(1000.0 * score / max) / 10.0;
    }
}
