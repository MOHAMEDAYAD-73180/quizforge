package pl.vistula.quizforge.quiz;

import java.time.Instant;
import java.util.List;

/** Request and response bodies for quizzes and questions. */
public final class QuizDtos {

    private QuizDtos() {
    }

    public record QuizRequest(String title, String description, Difficulty difficulty) {
    }

    /** options must contain exactly 4 texts; correctOption is "A".."D". */
    public record QuestionRequest(String text, List<String> options, String correctOption, String explanation) {
    }

    public record QuestionDto(Long id, int number, String text, List<String> options, String correctOption,
                              String explanation) {
        public static QuestionDto from(Question q) {
            return new QuestionDto(q.getId(), q.getSortOrder(), q.getText(), q.getOptions(), q.getCorrectOption(),
                    q.getExplanation());
        }
    }

    public record QuizSummaryDto(Long id, String title, String description, Difficulty difficulty, QuizStatus status,
                                 GeneratorType generator, int questionCount, Instant updatedAt) {
        public static QuizSummaryDto from(Quiz q) {
            return new QuizSummaryDto(q.getId(), q.getTitle(), q.getDescription(), q.getDifficulty(), q.getStatus(),
                    q.getGenerator(), q.getQuestions().size(), q.getUpdatedAt());
        }
    }

    public record QuizDto(Long id, String title, String description, String sourceText, Difficulty difficulty,
                          QuizStatus status, GeneratorType generator, boolean locked, Instant createdAt,
                          Instant updatedAt, List<QuestionDto> questions) {
        public static QuizDto from(Quiz q, boolean locked) {
            return new QuizDto(q.getId(), q.getTitle(), q.getDescription(), q.getSourceText(), q.getDifficulty(),
                    q.getStatus(), q.getGenerator(), locked, q.getCreatedAt(), q.getUpdatedAt(),
                    q.getQuestions().stream().map(QuestionDto::from).toList());
        }
    }

    /** Result of the quality check: duplicate question pairs and other warnings. */
    public record QualityReport(int questionCount, List<String> duplicates, List<String> warnings) {
    }
}
