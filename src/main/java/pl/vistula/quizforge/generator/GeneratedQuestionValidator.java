package pl.vistula.quizforge.generator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Checks every generated question before it is saved. AI output is never trusted blindly:
 * questions that break a rule are rejected and the reason is reported to the teacher.
 */
public final class GeneratedQuestionValidator {

    private GeneratedQuestionValidator() {
    }

    public record Result(List<GeneratedQuestion> accepted, List<String> rejected) {
    }

    public static Result validate(List<GeneratedQuestion> questions) {
        List<GeneratedQuestion> accepted = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        int n = 0;
        for (GeneratedQuestion q : questions) {
            n++;
            String problem = problemOf(q);
            if (problem == null) {
                accepted.add(normalize(q));
            } else {
                rejected.add("Question " + n + " rejected: " + problem);
            }
        }
        return new Result(accepted, rejected);
    }

    /** Returns null if the question is valid, otherwise a short description of the problem. */
    public static String problemOf(GeneratedQuestion q) {
        if (q == null) return "empty";
        if (q.text() == null || q.text().isBlank()) return "question text is missing";
        int len = q.text().trim().length();
        if (len < 10) return "question text is too short";
        if (len > 500) return "question text is longer than 500 characters";
        if (q.options() == null || q.options().size() != 4) return "it must have exactly 4 options";
        Set<String> seen = new HashSet<>();
        for (String o : q.options()) {
            if (o == null || o.isBlank()) return "an option is empty";
            if (o.trim().length() > 200) return "an option is longer than 200 characters";
            if (!seen.add(o.trim().toLowerCase(Locale.ROOT))) return "two options are the same";
        }
        if (q.correctIndex() < 0 || q.correctIndex() > 3) return "correct answer index must be 0-3";
        return null;
    }

    private static GeneratedQuestion normalize(GeneratedQuestion q) {
        String explanation = q.explanation() == null ? null : q.explanation().trim();
        if (explanation != null && explanation.length() > 1000) {
            explanation = explanation.substring(0, 997) + "...";
        }
        if (explanation != null && explanation.isEmpty()) {
            explanation = null;
        }
        return new GeneratedQuestion(q.text().trim(), q.options().stream().map(String::trim).toList(),
                q.correctIndex(), explanation);
    }
}
