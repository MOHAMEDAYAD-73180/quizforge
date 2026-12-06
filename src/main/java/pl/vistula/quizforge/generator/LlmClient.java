package pl.vistula.quizforge.generator;

/** Sends one chat request to a language model and returns the text of its answer. */
public interface LlmClient {

    String chat(String systemPrompt, String userPrompt);

    boolean isConfigured();

    String modelName();
}
