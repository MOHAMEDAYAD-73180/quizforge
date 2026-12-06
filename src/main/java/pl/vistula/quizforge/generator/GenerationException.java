package pl.vistula.quizforge.generator;

/** Thrown when a generator cannot produce questions (timeout, HTTP error, malformed JSON...). */
public class GenerationException extends RuntimeException {
    public GenerationException(String message) {
        super(message);
    }

    public GenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
