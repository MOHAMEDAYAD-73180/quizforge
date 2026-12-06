package pl.vistula.quizforge.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeneratedQuestionValidatorTest {

    private static GeneratedQuestion q(String text, List<String> options, int correct) {
        return new GeneratedQuestion(text, options, correct, "because");
    }

    @Test
    void acceptsValidQuestion() {
        GeneratedQuestionValidator.Result r = GeneratedQuestionValidator.validate(List.of(
                q("Which layer does IP belong to?", List.of("Network", "Transport", "Session", "Physical"), 0)));
        assertEquals(1, r.accepted().size());
        assertEquals(0, r.rejected().size());
    }

    @Test
    void rejectsBrokenQuestionsWithReasons() {
        GeneratedQuestionValidator.Result r = GeneratedQuestionValidator.validate(List.of(
                q("Too short", List.of("a", "b", "c", "d"), 0),
                q("Which option count is wrong here?", List.of("a", "b", "c"), 0),
                q("Which options are duplicated here?", List.of("a", "A", "c", "d"), 0),
                q("Which correct index is invalid here?", List.of("a", "b", "c", "d"), 4),
                q("Which option is empty in this question?", Arrays.asList("a", " ", "c", "d"), 1),
                q(null, List.of("a", "b", "c", "d"), 0)));
        assertEquals(0, r.accepted().size());
        assertEquals(6, r.rejected().size());
        assertTrue(r.rejected().get(1).contains("exactly 4 options"));
        assertTrue(r.rejected().get(2).contains("same"));
        assertTrue(r.rejected().get(3).contains("0-3"));
    }

    @Test
    void trimsAcceptedQuestions() {
        GeneratedQuestionValidator.Result r = GeneratedQuestionValidator.validate(List.of(
                new GeneratedQuestion("  What is HTTP status 404?  ", List.of(" Not Found ", "OK", "Created", "Error"), 0, "  ")));
        GeneratedQuestion g = r.accepted().get(0);
        assertEquals("What is HTTP status 404?", g.text());
        assertEquals("Not Found", g.options().get(0));
        assertNull(g.explanation());
    }
}
