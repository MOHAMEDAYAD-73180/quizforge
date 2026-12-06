package pl.vistula.quizforge.session;

import java.time.Instant;
import java.util.List;
import pl.vistula.quizforge.stats.StatsDtos.SessionStats;

public final class SessionDtos {

    private SessionDtos() {
    }

    /** closesInMinutes is optional (null = stays open until the teacher closes it). */
    public record CreateSessionRequest(Integer closesInMinutes) {
    }

    public record SessionDto(Long id, Long quizId, String quizTitle, String accessCode, SessionStatus status,
                             boolean open, Instant createdAt, Instant closesAt) {
        public static SessionDto from(QuizSession s) {
            return new SessionDto(s.getId(), s.getQuiz().getId(), s.getQuiz().getTitle(), s.getAccessCode(),
                    s.getStatus(), s.isOpenNow(), s.getCreatedAt(), s.getClosesAt());
        }
    }

    // ----- student side (no correct answers are sent before submitting!) -----

    public record PublicQuestion(Long id, int number, String text, List<String> options) {
    }

    public record PublicQuiz(String accessCode, String title, String description, String difficulty,
                             Instant closesAt, List<PublicQuestion> questions) {
    }

    public record AnswerRequest(Long questionId, String option) {
    }

    public record SubmitRequest(String studentName, String studentId, List<AnswerRequest> answers) {
    }

    public record QuestionResult(Long questionId, int number, String text, List<String> options,
                                 String chosenOption, String correctOption, boolean correct, String explanation) {
    }

    public record AttemptResult(Long attemptId, String studentName, String studentId, int score, int maxScore,
                                double percent, Instant submittedAt, List<QuestionResult> questions) {
    }

    // ----- teacher side -----

    public record AttemptRow(Long attemptId, String studentName, String studentId, int score, int maxScore,
                             double percent, Instant submittedAt) {
    }

    public record SessionResults(SessionDto session, SessionStats stats, List<AttemptRow> attempts) {
    }
}
