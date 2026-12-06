package pl.vistula.quizforge.generator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import pl.vistula.quizforge.quiz.Difficulty;

/**
 * AI generator: asks the language model for questions in a fixed JSON format (structured output)
 * and parses the answer. Malformed output throws {@link GenerationException}, so the service can
 * fall back to the rule-based generator.
 */
@Component
public class LlmQuizGenerator implements QuizGenerator {

    static final int MAX_SOURCE_CHARS = 12_000;

    static final String SYSTEM_PROMPT = """
            You are an assistant for teachers. You write multiple-choice quiz questions based only on the
            text the teacher gives you. You always reply with one JSON object and nothing else.""";

    private final LlmClient client;
    private final ObjectMapper mapper;

    public LlmQuizGenerator(LlmClient client, ObjectMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    public boolean isConfigured() {
        return client.isConfigured();
    }

    public String modelName() {
        return client.modelName();
    }

    @Override
    public List<GeneratedQuestion> generate(GenerationRequest request) {
        String answer = client.chat(SYSTEM_PROMPT, buildPrompt(request));
        return parse(answer);
    }

    static String buildPrompt(GenerationRequest request) {
        String text = request.sourceText();
        if (text.length() > MAX_SOURCE_CHARS) {
            text = text.substring(0, MAX_SOURCE_CHARS);
        }
        return """
                Create exactly %d multiple-choice questions about the TEXT below.
                Difficulty: %s - %s
                Rules:
                - Use only facts that are stated in the text.
                - Every question has exactly 4 different options and exactly one correct option.
                - Wrong options must be plausible, not silly.
                - Do not repeat the same question in different words.
                - "explanation" says in one sentence why the correct option is right, based on the text.
                Reply with JSON in exactly this format:
                {"questions":[{"question":"...","options":["...","...","...","..."],"correctIndex":0,"explanation":"..."}]}
                correctIndex is the position (0-3) of the correct option in "options".

                TEXT:
                \"\"\"
                %s
                \"\"\"
                """.formatted(request.questionCount(), request.difficulty(), describe(request.difficulty()), text);
    }

    static String describe(Difficulty d) {
        return switch (d) {
            case EASY -> "simple recall of facts stated directly in the text.";
            case MEDIUM -> "understanding of the main ideas; some questions combine two facts.";
            case HARD -> "deeper understanding: comparisons, consequences and applying the ideas to a new example.";
        };
    }

    /** Parses the model answer. Accepts the JSON wrapped in ```json fences or with text around it. */
    List<GeneratedQuestion> parse(String answer) {
        if (answer == null || answer.isBlank()) {
            throw new GenerationException("AI returned an empty answer");
        }
        int start = answer.indexOf('{');
        int end = answer.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new GenerationException("AI answer is not JSON");
        }
        JsonNode root;
        try {
            root = mapper.readTree(answer.substring(start, end + 1));
        } catch (JsonProcessingException e) {
            throw new GenerationException("AI answer is malformed JSON", e);
        }
        JsonNode items = root.path("questions");
        if (!items.isArray()) {
            throw new GenerationException("AI answer has no \"questions\" array");
        }
        List<GeneratedQuestion> result = new ArrayList<>();
        for (JsonNode item : items) {
            String text = firstText(item, "question", "text");
            List<String> options = new ArrayList<>();
            item.path("options").forEach(o -> options.add(o.isTextual() ? o.asText() : null));
            int correct = item.has("correctIndex") && item.get("correctIndex").canConvertToInt()
                    ? item.get("correctIndex").asInt() : -1;
            result.add(new GeneratedQuestion(text, options, correct, firstText(item, "explanation")));
        }
        return result;
    }

    private static String firstText(JsonNode node, String... names) {
        for (String n : names) {
            if (node.path(n).isTextual()) {
                return node.path(n).asText();
            }
        }
        return null;
    }
}
