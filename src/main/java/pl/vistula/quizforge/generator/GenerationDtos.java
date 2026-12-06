package pl.vistula.quizforge.generator;

import java.util.List;
import pl.vistula.quizforge.quiz.Difficulty;
import pl.vistula.quizforge.quiz.GeneratorType;
import pl.vistula.quizforge.quiz.QuizDtos.QuizDto;

public final class GenerationDtos {

    private GenerationDtos() {
    }

    public record GenerateRequest(String title, String sourceText, Integer questionCount, Difficulty difficulty,
                                  GenerationMode mode) {
    }

    /** What happened during generation, shown to the teacher next to the new quiz. */
    public record GenerationReport(GenerationMode requestedMode, GeneratorType generatorUsed, String model,
                                   String fallbackReason, int requested, int produced, int accepted,
                                   List<String> rejected, long durationMs) {
    }

    public record GenerateResponse(QuizDto quiz, GenerationReport report) {
    }
}
