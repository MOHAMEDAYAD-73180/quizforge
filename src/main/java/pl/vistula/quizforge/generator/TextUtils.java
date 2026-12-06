package pl.vistula.quizforge.generator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Text helpers shared by the rule-based generator and the duplicate detector. */
public final class TextUtils {

    private TextUtils() {
    }

    public static final Set<String> STOPWORDS = Set.of(
            "the", "a", "an", "and", "or", "but", "if", "then", "than", "that", "this", "these", "those", "there",
            "is", "are", "was", "were", "be", "been", "being", "has", "have", "had", "does", "did", "do", "done",
            "of", "in", "on", "at", "to", "for", "from", "by", "with", "about", "into", "over", "under", "between",
            "as", "it", "its", "they", "them", "their", "we", "our", "you", "your", "he", "she", "his", "her",
            "which", "who", "whom", "whose", "what", "when", "where", "why", "how", "also", "can", "could",
            "will", "would", "should", "may", "might", "must", "not", "no", "yes", "such", "each", "every",
            "other", "some", "many", "most", "more", "much", "very", "only", "just", "same", "both", "all",
            "any", "one", "two", "use", "used", "uses", "using", "called", "known", "often", "usually",
            "while", "because", "after", "before", "during", "without", "within", "through", "complete",
            "sentence", "following", "true", "false");

    /** Splits text into sentences at . ! ? followed by whitespace. */
    public static List<String> sentences(String text) {
        String normalized = text.replaceAll("\\s+", " ").trim();
        List<String> result = new ArrayList<>();
        for (String s : normalized.split("(?<=[.!?])\\s+")) {
            String t = s.trim();
            if (!t.isEmpty()) {
                result.add(t);
            }
        }
        return result;
    }

    /** Words of a sentence (letters, digits, hyphens), punctuation removed. */
    public static List<String> words(String sentence) {
        return Arrays.stream(sentence.split("[^\\p{L}\\p{N}-]+"))
                .map(w -> w.replaceAll("^-+|-+$", ""))
                .filter(w -> !w.isEmpty())
                .toList();
    }

    /** Lower-case content words (no stopwords, no 1-2 letter words) as a set, used for similarity. */
    public static Set<String> contentTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String w : words(text.toLowerCase(Locale.ROOT))) {
            if (w.length() > 2 && !STOPWORDS.contains(w)) {
                tokens.add(w);
            }
        }
        return tokens;
    }

    public static boolean isStopword(String word) {
        return STOPWORDS.contains(word.toLowerCase(Locale.ROOT));
    }
}
