package pl.vistula.quizforge.generator;

import java.util.List;

/** Common interface of the AI generator and the rule-based generator. */
public interface QuizGenerator {
    List<GeneratedQuestion> generate(GenerationRequest request);
}
