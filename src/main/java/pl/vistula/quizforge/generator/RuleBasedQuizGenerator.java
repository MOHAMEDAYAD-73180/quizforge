package pl.vistula.quizforge.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import pl.vistula.quizforge.quiz.Difficulty;

/**
 * Generator that works without AI ("baseline"). It builds fill-in-the-blank questions:
 * 1. split the text into sentences,
 * 2. in each sentence pick the most important word (key term),
 * 3. replace it with "_____",
 * 4. take 3 wrong options (distractors) from key terms of other sentences.
 * It is deterministic: the same text always gives the same quiz, which makes it easy to test.
 * It is also the fallback when the AI is not configured or fails.
 */
@Component
public class RuleBasedQuizGenerator implements QuizGenerator {

    static final int MIN_WORDS = 6;
    static final int MAX_WORDS = 45;
    static final String BLANK = "_____";

    @Override
    public List<GeneratedQuestion> generate(GenerationRequest request) {
        List<String> sentences = TextUtils.sentences(request.sourceText()).stream()
                .filter(s -> {
                    int n = TextUtils.words(s).size();
                    return n >= MIN_WORDS && n <= MAX_WORDS;
                })
                .toList();

        // key term of every sentence + a pool of all candidate terms (used as distractors)
        Map<String, String> keyTermOfSentence = new LinkedHashMap<>();
        Map<String, String> pool = new LinkedHashMap<>(); // lower-case -> original form
        for (String s : sentences) {
            List<String> candidates = candidates(s);
            for (String c : candidates) {
                pool.putIfAbsent(c.toLowerCase(Locale.ROOT), c);
            }
            if (!candidates.isEmpty()) {
                keyTermOfSentence.put(s, best(candidates, request.difficulty()));
            }
        }
        if (pool.size() < 4) {
            throw new GenerationException("The text is too short: at least 4 different key terms are needed");
        }

        Random random = new Random(request.sourceText().hashCode());
        List<GeneratedQuestion> result = new ArrayList<>();
        List<String> usedAnswers = new ArrayList<>();
        for (Map.Entry<String, String> e : keyTermOfSentence.entrySet()) {
            if (result.size() >= request.questionCount()) {
                break;
            }
            String sentence = e.getKey();
            String answer = e.getValue();
            if (usedAnswers.contains(answer.toLowerCase(Locale.ROOT))) {
                continue; // do not ask about the same term twice
            }
            List<String> distractors = distractors(answer, sentence, pool, request.difficulty(), random);
            if (distractors.size() < 3) {
                continue;
            }
            List<String> options = new ArrayList<>(distractors);
            options.add(answer);
            Collections.shuffle(options, random);
            String text = "Fill in the blank: " + blank(sentence, answer);
            result.add(new GeneratedQuestion(text, options, options.indexOf(answer),
                    "From the text: \"" + sentence + "\""));
            usedAnswers.add(answer.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    /** Candidate key terms: not a stopword, at least 4 characters (or a number). */
    static List<String> candidates(String sentence) {
        List<String> words = TextUtils.words(sentence);
        List<String> result = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            boolean number = w.chars().allMatch(Character::isDigit);
            if (TextUtils.isStopword(w) || (!number && w.length() < 4)) {
                continue;
            }
            // the first word of a sentence is capitalised anyway, so it is a weaker candidate
            if (i == 0 && !isAcronym(w)) {
                continue;
            }
            result.add(w);
        }
        return result;
    }

    /** Picks the key term. EASY prefers names/acronyms/numbers; HARD prefers long technical words. */
    static String best(List<String> candidates, Difficulty difficulty) {
        Comparator<String> byScore = Comparator.comparingInt(w -> score(w, difficulty));
        return candidates.stream().max(byScore).orElseThrow();
    }

    static int score(String w, Difficulty difficulty) {
        boolean capital = Character.isUpperCase(w.charAt(0));
        boolean number = w.chars().anyMatch(Character::isDigit);
        int score = w.length();
        if (difficulty == Difficulty.EASY) {
            score += (capital ? 6 : 0) + (number ? 6 : 0) + (isAcronym(w) ? 4 : 0);
        } else if (difficulty == Difficulty.MEDIUM) {
            score += (capital ? 3 : 0) + (number ? 3 : 0) + (isAcronym(w) ? 3 : 0);
        } else {
            score += w.length(); // HARD: long words count double
        }
        return score;
    }

    /**
     * Wrong options from the pool. HARD: distractors that look like the answer (same kind of word,
     * similar length). EASY: random terms. They must not appear in the question sentence itself.
     */
    static List<String> distractors(String answer, String sentence, Map<String, String> pool,
                                    Difficulty difficulty, Random random) {
        String sentenceLower = sentence.toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        for (String candidate : pool.values()) {
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.equals(answer.toLowerCase(Locale.ROOT)) || containsWord(sentenceLower, lower)) {
                continue;
            }
            options.add(candidate);
        }
        if (difficulty == Difficulty.EASY) {
            Collections.shuffle(options, random);
        } else {
            Collections.shuffle(options, random); // random order first, so equal scores are mixed
            options.sort(Comparator.comparingInt(o -> distance(o, answer)));
        }
        return options.stream().limit(3).toList();
    }

    /** Smaller = more similar to the answer (kind of word and length). */
    static int distance(String option, String answer) {
        int d = Math.abs(option.length() - answer.length());
        if (Character.isUpperCase(option.charAt(0)) != Character.isUpperCase(answer.charAt(0))) d += 5;
        if (isAcronym(option) != isAcronym(answer)) d += 5;
        boolean optNum = option.chars().anyMatch(Character::isDigit);
        boolean ansNum = answer.chars().anyMatch(Character::isDigit);
        if (optNum != ansNum) d += 10;
        return d;
    }

    static String blank(String sentence, String answer) {
        Matcher m = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(answer) + "(?![\\p{L}\\p{N}])")
                .matcher(sentence);
        return m.replaceAll(BLANK);
    }

    private static boolean containsWord(String textLower, String wordLower) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(wordLower) + "(?![\\p{L}\\p{N}])")
                .matcher(textLower).find();
    }

    private static boolean isAcronym(String w) {
        return w.length() >= 2 && w.chars().filter(Character::isLetter).allMatch(Character::isUpperCase)
                && w.chars().anyMatch(Character::isLetter);
    }
}
