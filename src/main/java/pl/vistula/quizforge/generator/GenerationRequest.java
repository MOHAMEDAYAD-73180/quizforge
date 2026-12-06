package pl.vistula.quizforge.generator;

import pl.vistula.quizforge.quiz.Difficulty;

public record GenerationRequest(String sourceText, int questionCount, Difficulty difficulty) {
}
