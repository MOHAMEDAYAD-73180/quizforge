package pl.vistula.quizforge.generator;

import java.util.List;

/** A question produced by a generator, before it is validated and saved. correctIndex is 0..3. */
public record GeneratedQuestion(String text, List<String> options, int correctIndex, String explanation) {
}
