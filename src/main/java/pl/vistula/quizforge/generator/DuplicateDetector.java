package pl.vistula.quizforge.generator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Detects near-duplicate questions with the Jaccard similarity of their content words:
 * |A ∩ B| / |A ∪ B|. 1.0 = same words, 0.0 = nothing in common.
 */
public final class DuplicateDetector {

    public static final double THRESHOLD = 0.75;

    private DuplicateDetector() {
    }

    public static double similarity(String a, String b) {
        Set<String> ta = TextUtils.contentTokens(a);
        Set<String> tb = TextUtils.contentTokens(b);
        if (ta.isEmpty() && tb.isEmpty()) {
            return a.trim().equalsIgnoreCase(b.trim()) ? 1.0 : 0.0;
        }
        Set<String> intersection = new HashSet<>(ta);
        intersection.retainAll(tb);
        Set<String> union = new HashSet<>(ta);
        union.addAll(tb);
        return (double) intersection.size() / union.size();
    }

    public static boolean isDuplicate(String a, String b) {
        return similarity(a, b) >= THRESHOLD;
    }

    /** Keeps the first question of every group of near-duplicates and adds one message per removed question to removedLog. */
    public static List<GeneratedQuestion> removeDuplicates(List<GeneratedQuestion> questions, List<String> removedLog) {
        List<GeneratedQuestion> kept = new ArrayList<>();
        for (GeneratedQuestion q : questions) {
            boolean duplicate = kept.stream().anyMatch(k -> isDuplicate(k.text(), q.text()));
            if (duplicate) {
                removedLog.add("Duplicate removed: \"" + shorten(q.text()) + "\"");
            } else {
                kept.add(q);
            }
        }
        return kept;
    }

    /** All pairs (1-based numbers) of near-duplicate texts, for the quiz quality report. */
    public static List<String> duplicatePairs(List<String> texts) {
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            for (int j = i + 1; j < texts.size(); j++) {
                double s = similarity(texts.get(i), texts.get(j));
                if (s >= THRESHOLD) {
                    pairs.add("Questions " + (i + 1) + " and " + (j + 1) + " are " + Math.round(s * 100) + "% similar");
                }
            }
        }
        return pairs;
    }

    static String shorten(String s) {
        return s.length() <= 60 ? s : s.substring(0, 57) + "...";
    }
}
