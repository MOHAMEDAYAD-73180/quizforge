package pl.vistula.quizforge.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import pl.vistula.quizforge.quiz.Difficulty;

/** Uses a fake LLM client (deterministic mock), so no network and no API key are needed. */
class LlmQuizGeneratorTest {

    /** Returns a fixed answer and remembers the prompt it received. */
    static class FakeLlmClient implements LlmClient {
        final String answer;
        String lastPrompt;

        FakeLlmClient(String answer) {
            this.answer = answer;
        }

        @Override
        public String chat(String systemPrompt, String userPrompt) {
            lastPrompt = userPrompt;
            return answer;
        }

        @Override
        public boolean isConfigured() {
            return true;
        }

        @Override
        public String modelName() {
            return "fake-model";
        }
    }

    private static final GenerationRequest REQUEST =
            new GenerationRequest("Some educational text about networks. ".repeat(5), 2, Difficulty.HARD);

    private static LlmQuizGenerator generator(String answer) {
        return new LlmQuizGenerator(new FakeLlmClient(answer), new ObjectMapper());
    }

    @Test
    void parsesStructuredJsonEvenInsideCodeFence() {
        String answer = """
                ```json
                {"questions":[
                  {"question":"Which layer does IP belong to?","options":["Network","Transport","Session","Physical"],
                   "correctIndex":0,"explanation":"IP is a layer 3 protocol."},
                  {"question":"Which protocol is connection-oriented?","options":["UDP","TCP","IP","ICMP"],"correctIndex":1}
                ]}
                ```""";
        List<GeneratedQuestion> questions = generator(answer).generate(REQUEST);
        assertEquals(2, questions.size());
        assertEquals("Which layer does IP belong to?", questions.get(0).text());
        assertEquals(0, questions.get(0).correctIndex());
        assertEquals("TCP", questions.get(1).options().get(questions.get(1).correctIndex()));
    }

    @Test
    void promptContainsCountDifficultyAndText() {
        FakeLlmClient client = new FakeLlmClient("{\"questions\":[]}");
        new LlmQuizGenerator(client, new ObjectMapper()).generate(REQUEST);
        assertTrue(client.lastPrompt.contains("exactly 2 multiple-choice questions"));
        assertTrue(client.lastPrompt.contains("HARD"));
        assertTrue(client.lastPrompt.contains("educational text about networks"));
    }

    @Test
    void malformedJsonThrows() {
        assertThrows(GenerationException.class, () -> generator("{\"questions\": [ oops").generate(REQUEST));
        assertThrows(GenerationException.class, () -> generator("Sorry, I cannot help").generate(REQUEST));
        assertThrows(GenerationException.class, () -> generator("{\"items\":[]}").generate(REQUEST));
    }

    @Test
    void missingCorrectIndexBecomesInvalidQuestion() {
        List<GeneratedQuestion> questions = generator(
                "{\"questions\":[{\"question\":\"Which protocol is used?\",\"options\":[\"a\",\"b\",\"c\",\"d\"]}]}")
                .generate(REQUEST);
        assertEquals(1, questions.size());
        assertEquals(-1, questions.get(0).correctIndex());
        assertEquals(1, GeneratedQuestionValidator.validate(questions).rejected().size());
    }
}
