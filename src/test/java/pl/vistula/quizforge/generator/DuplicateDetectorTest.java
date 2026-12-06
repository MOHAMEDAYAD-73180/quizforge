package pl.vistula.quizforge.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DuplicateDetectorTest {

    @Test
    void sameQuestionInOtherWordsIsDuplicate() {
        assertTrue(DuplicateDetector.isDuplicate("Which gas is released during the light reactions?",
                "Which gas is released in the light reactions?"));
    }

    @Test
    void differentQuestionsAreNotDuplicates() {
        assertTrue(!DuplicateDetector.isDuplicate("Which gas is released during the light reactions?",
                "Where does photosynthesis mainly take place?"));
    }

    @Test
    void removeDuplicatesKeepsFirstAndLogsRemoved() {
        List<String> log = new ArrayList<>();
        List<GeneratedQuestion> kept = DuplicateDetector.removeDuplicates(List.of(
                new GeneratedQuestion("What does the Calvin cycle build?", List.of("a", "b", "c", "d"), 0, null),
                new GeneratedQuestion("What does the Calvin cycle build ?", List.of("a", "b", "c", "d"), 0, null),
                new GeneratedQuestion("Which pigment absorbs red light?", List.of("a", "b", "c", "d"), 0, null)), log);
        assertEquals(2, kept.size());
        assertEquals(1, log.size());
    }

    @Test
    void reportsDuplicatePairsWithNumbers() {
        List<String> pairs = DuplicateDetector.duplicatePairs(List.of(
                "Which layer is IP in?", "What is TCP?", "Which layer is IP in"));
        assertEquals(1, pairs.size());
        assertTrue(pairs.get(0).startsWith("Questions 1 and 3"));
    }
}
