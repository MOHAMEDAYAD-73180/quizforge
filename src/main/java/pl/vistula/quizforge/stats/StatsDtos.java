package pl.vistula.quizforge.stats;

import java.util.List;

public final class StatsDtos {

    private StatsDtos() {
    }

    /** answered = students who saw it; correct = answered right; chosen = how often A/B/C/D was picked. */
    public record QuestionStat(Long questionId, int number, String text, String correctOption, int answered,
                               int correct, int skipped, double successRate, List<Integer> chosen,
                               String mostCommonWrongOption) {
    }

    public record Bucket(String range, int count) {
    }

    public record SessionStats(int attempts, Double averagePercent, Double minPercent, Double maxPercent,
                               List<Bucket> distribution, List<QuestionStat> questions) {
    }

    public record HardQuestion(Long questionId, String quizTitle, int number, String text, int answered,
                               double successRate) {
    }

    public record QuizOverview(Long quizId, String title, String generator, int sessions, int attempts,
                               Double averagePercent) {
    }

    public record GeneratorComparison(String generator, int quizzes, int attempts, Double averagePercent) {
    }

    public record Dashboard(int quizzes, int publishedQuizzes, int sessions, int openSessions, int attempts,
                            Double averagePercent, List<QuizOverview> quizOverview,
                            List<HardQuestion> hardestQuestions, List<GeneratorComparison> generators) {
    }
}
