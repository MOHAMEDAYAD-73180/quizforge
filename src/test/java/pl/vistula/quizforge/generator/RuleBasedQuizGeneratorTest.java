package pl.vistula.quizforge.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import pl.vistula.quizforge.quiz.Difficulty;

class RuleBasedQuizGeneratorTest {

    static final String TEXT = "Photosynthesis is the process plants use to turn light energy into chemical energy. "
            + "It takes place mainly in the Chloroplasts of leaf cells. "
            + "The green pigment Chlorophyll absorbs mostly blue and red light. "
            + "During the light reactions, water molecules are split and Oxygen is released as a by-product. "
            + "The Calvin cycle uses carbon dioxide from the air to build Glucose. "
            + "Plants absorb carbon dioxide through small pores called Stomata on the underside of leaves.";

    private final RuleBasedQuizGenerator generator = new RuleBasedQuizGenerator();

    @Test
    void generatesRequestedNumberOfQuestions() {
        List<GeneratedQuestion> questions = generator.generate(new GenerationRequest(TEXT, 4, Difficulty.MEDIUM));
        assertEquals(4, questions.size());
    }

    @Test
    void everyQuestionIsValidFillInTheBlank() {
        List<GeneratedQuestion> questions = generator.generate(new GenerationRequest(TEXT, 6, Difficulty.HARD));
        assertTrue(questions.size() >= 4, "expected at least 4 questions, got " + questions.size());
        for (GeneratedQuestion q : questions) {
            assertTrue(q.text().contains(RuleBasedQuizGenerator.BLANK), "blank missing: " + q.text());
            assertEquals(4, q.options().size());
            assertEquals(4, new HashSet<>(q.options()).size(), "options must be different: " + q.options());
            assertTrue(q.correctIndex() >= 0 && q.correctIndex() <= 3);
            // the correct answer must not still be visible in the question
            String answer = q.options().get(q.correctIndex());
            assertTrue(!q.text().contains(" " + answer + " "), "answer visible in question: " + q.text());
            assertNull(GeneratedQuestionValidator.problemOf(q));
        }
    }

    @Test
    void sameTextGivesSameQuiz() {
        GenerationRequest req = new GenerationRequest(TEXT, 5, Difficulty.EASY);
        assertEquals(generator.generate(req), generator.generate(req));
    }

    @Test
    void neverAsksAboutTheSameTermTwice() {
        List<GeneratedQuestion> questions = generator.generate(new GenerationRequest(TEXT, 10, Difficulty.MEDIUM));
        HashSet<String> answers = new HashSet<>();
        for (GeneratedQuestion q : questions) {
            assertTrue(answers.add(q.options().get(q.correctIndex()).toLowerCase()), "repeated answer");
        }
    }

    @Test
    void tooShortTextThrows() {
        assertThrows(GenerationException.class,
                () -> generator.generate(new GenerationRequest("Short text. Nothing here.", 3, Difficulty.EASY)));
    }

    @Test
    void blankReplacesWholeWordOnly() {
        assertEquals("The _____ is not a cathode.", RuleBasedQuizGenerator.blank("The cat is not a cathode.", "cat"));
    }
}
