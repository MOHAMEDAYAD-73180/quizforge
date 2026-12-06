package pl.vistula.quizforge.stats;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.vistula.quizforge.stats.StatsDtos.Bucket;
import pl.vistula.quizforge.stats.StatsDtos.Dashboard;
import pl.vistula.quizforge.stats.StatsDtos.GeneratorComparison;
import pl.vistula.quizforge.stats.StatsDtos.HardQuestion;
import pl.vistula.quizforge.stats.StatsDtos.QuestionStat;
import pl.vistula.quizforge.stats.StatsDtos.QuizOverview;
import pl.vistula.quizforge.stats.StatsDtos.SessionStats;

/**
 * Hand-written SQL for statistics ("practical SQL"): JOINs, LEFT JOINs, GROUP BY, HAVING,
 * aggregate functions, CASE expressions and sub-queries. Runs on PostgreSQL and on H2.
 * All values come in as "?" parameters (prepared statements), never by string concatenation,
 * so SQL injection is not possible.
 */
@Repository
public class StatsRepository {

    private static final String[] BUCKETS = {"0-19%", "20-39%", "40-59%", "60-79%", "80-100%"};

    private final JdbcTemplate jdbc;

    public StatsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ one session

    public SessionStats sessionStats(Long sessionId, Long quizId) {
        // 1) count, average, minimum and maximum score in percent
        Object[] summary = jdbc.queryForObject("""
                SELECT COUNT(*)                                   AS attempts,
                       AVG(100.0 * score / NULLIF(max_score, 0))  AS avg_pct,
                       MIN(100.0 * score / NULLIF(max_score, 0))  AS min_pct,
                       MAX(100.0 * score / NULLIF(max_score, 0))  AS max_pct
                FROM attempt
                WHERE session_id = ?
                """, (rs, i) -> new Object[]{rs.getInt("attempts"), dbl(rs, "avg_pct"), dbl(rs, "min_pct"),
                dbl(rs, "max_pct")}, sessionId);

        // 2) score distribution in 5 buckets of 20 %
        int[] counts = new int[BUCKETS.length];
        jdbc.query("""
                SELECT bucket, COUNT(*) AS students
                FROM (SELECT CASE
                                 WHEN 100.0 * score / NULLIF(max_score, 0) >= 80 THEN 4
                                 WHEN 100.0 * score / NULLIF(max_score, 0) >= 60 THEN 3
                                 WHEN 100.0 * score / NULLIF(max_score, 0) >= 40 THEN 2
                                 WHEN 100.0 * score / NULLIF(max_score, 0) >= 20 THEN 1
                                 ELSE 0
                             END AS bucket
                      FROM attempt
                      WHERE session_id = ?) AS scored
                GROUP BY bucket
                """, rs -> {
            counts[rs.getInt("bucket")] = rs.getInt("students");
        }, sessionId);
        List<Bucket> distribution = new ArrayList<>();
        for (int i = 0; i < BUCKETS.length; i++) {
            distribution.add(new Bucket(BUCKETS[i], counts[i]));
        }

        // 3) per question: how many answered, how many correct, how often each option was chosen
        List<QuestionStat> questions = jdbc.query("""
                SELECT q.id, q.sort_order, q.question_text, q.correct_option,
                       COUNT(a.id)                                                       AS answered,
                       COALESCE(SUM(CASE WHEN a.correct THEN 1 ELSE 0 END), 0)           AS correct,
                       COALESCE(SUM(CASE WHEN a.chosen_option IS NULL AND a.id IS NOT NULL
                                         THEN 1 ELSE 0 END), 0)                          AS skipped,
                       COALESCE(SUM(CASE WHEN a.chosen_option = 'A' THEN 1 ELSE 0 END), 0) AS chose_a,
                       COALESCE(SUM(CASE WHEN a.chosen_option = 'B' THEN 1 ELSE 0 END), 0) AS chose_b,
                       COALESCE(SUM(CASE WHEN a.chosen_option = 'C' THEN 1 ELSE 0 END), 0) AS chose_c,
                       COALESCE(SUM(CASE WHEN a.chosen_option = 'D' THEN 1 ELSE 0 END), 0) AS chose_d
                FROM question q
                LEFT JOIN answer a
                       ON a.question_id = q.id
                      AND a.attempt_id IN (SELECT t.id FROM attempt t WHERE t.session_id = ?)
                WHERE q.quiz_id = ?
                GROUP BY q.id, q.sort_order, q.question_text, q.correct_option
                ORDER BY q.sort_order
                """, (rs, i) -> questionStat(rs), sessionId, quizId);

        return new SessionStats((Integer) summary[0], (Double) summary[1], (Double) summary[2], (Double) summary[3],
                distribution, questions);
    }

    private static QuestionStat questionStat(ResultSet rs) throws SQLException {
        int answered = rs.getInt("answered");
        int correct = rs.getInt("correct");
        List<Integer> chosen = List.of(rs.getInt("chose_a"), rs.getInt("chose_b"), rs.getInt("chose_c"),
                rs.getInt("chose_d"));
        String correctOption = rs.getString("correct_option");
        // the wrong option chosen most often = the most common misconception
        String commonWrong = null;
        int best = 0;
        String letters = "ABCD";
        for (int i = 0; i < 4; i++) {
            String letter = String.valueOf(letters.charAt(i));
            if (!letter.equals(correctOption) && chosen.get(i) > best) {
                best = chosen.get(i);
                commonWrong = letter;
            }
        }
        return new QuestionStat(rs.getLong("id"), rs.getInt("sort_order"), rs.getString("question_text"),
                correctOption, answered, correct, rs.getInt("skipped"), rate(correct, answered), chosen, commonWrong);
    }

    // ------------------------------------------------------------------ teacher dashboard

    public Dashboard dashboard(Long teacherId) {
        Object[] totals = jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM quiz WHERE teacher_id = ?)                          AS quizzes,
                       (SELECT COUNT(*) FROM quiz WHERE teacher_id = ? AND status = 'PUBLISHED') AS published,
                       (SELECT COUNT(*) FROM quiz_session s JOIN quiz q ON q.id = s.quiz_id
                         WHERE q.teacher_id = ?)                                                 AS sessions,
                       (SELECT COUNT(*) FROM quiz_session s JOIN quiz q ON q.id = s.quiz_id
                         WHERE q.teacher_id = ? AND s.status = 'OPEN'
                           AND (s.closes_at IS NULL OR s.closes_at > CURRENT_TIMESTAMP))         AS open_sessions,
                       (SELECT COUNT(*) FROM attempt t
                          JOIN quiz_session s ON s.id = t.session_id
                          JOIN quiz q ON q.id = s.quiz_id
                         WHERE q.teacher_id = ?)                                                 AS attempts,
                       (SELECT AVG(100.0 * t.score / NULLIF(t.max_score, 0)) FROM attempt t
                          JOIN quiz_session s ON s.id = t.session_id
                          JOIN quiz q ON q.id = s.quiz_id
                         WHERE q.teacher_id = ?)                                                 AS avg_pct
                """, (rs, i) -> new Object[]{rs.getInt("quizzes"), rs.getInt("published"), rs.getInt("sessions"),
                rs.getInt("open_sessions"), rs.getInt("attempts"), dbl(rs, "avg_pct")},
                teacherId, teacherId, teacherId, teacherId, teacherId, teacherId);

        List<QuizOverview> overview = jdbc.query("""
                SELECT qz.id, qz.title, qz.generator,
                       COUNT(DISTINCT s.id)                          AS sessions,
                       COUNT(t.id)                                   AS attempts,
                       AVG(100.0 * t.score / NULLIF(t.max_score, 0)) AS avg_pct
                FROM quiz qz
                LEFT JOIN quiz_session s ON s.quiz_id = qz.id
                LEFT JOIN attempt t      ON t.session_id = s.id
                WHERE qz.teacher_id = ?
                GROUP BY qz.id, qz.title, qz.generator
                ORDER BY attempts DESC, qz.title
                """, (rs, i) -> new QuizOverview(rs.getLong("id"), rs.getString("title"), rs.getString("generator"),
                rs.getInt("sessions"), rs.getInt("attempts"), dbl(rs, "avg_pct")), teacherId);

        List<HardQuestion> hardest = jdbc.query("""
                SELECT q.id, qz.title, q.sort_order, q.question_text,
                       COUNT(a.id)                                AS answered,
                       SUM(CASE WHEN a.correct THEN 1 ELSE 0 END) AS correct
                FROM answer a
                JOIN question q ON q.id = a.question_id
                JOIN quiz qz    ON qz.id = q.quiz_id
                WHERE qz.teacher_id = ?
                GROUP BY q.id, qz.title, q.sort_order, q.question_text
                HAVING COUNT(a.id) >= 1
                ORDER BY 1.0 * SUM(CASE WHEN a.correct THEN 1 ELSE 0 END) / COUNT(a.id) ASC, COUNT(a.id) DESC
                LIMIT 5
                """, (rs, i) -> new HardQuestion(rs.getLong("id"), rs.getString("title"), rs.getInt("sort_order"),
                rs.getString("question_text"), rs.getInt("answered"), rate(rs.getInt("correct"), rs.getInt("answered"))),
                teacherId);

        // compares how students do on AI-generated vs rule-based vs manual quizzes
        List<GeneratorComparison> generators = jdbc.query("""
                SELECT qz.generator,
                       COUNT(DISTINCT qz.id)                         AS quizzes,
                       COUNT(t.id)                                   AS attempts,
                       AVG(100.0 * t.score / NULLIF(t.max_score, 0)) AS avg_pct
                FROM quiz qz
                LEFT JOIN quiz_session s ON s.quiz_id = qz.id
                LEFT JOIN attempt t      ON t.session_id = s.id
                WHERE qz.teacher_id = ?
                GROUP BY qz.generator
                ORDER BY qz.generator
                """, (rs, i) -> new GeneratorComparison(rs.getString("generator"), rs.getInt("quizzes"),
                rs.getInt("attempts"), dbl(rs, "avg_pct")), teacherId);

        return new Dashboard((Integer) totals[0], (Integer) totals[1], (Integer) totals[2], (Integer) totals[3],
                (Integer) totals[4], (Double) totals[5], overview, hardest, generators);
    }

    // ------------------------------------------------------------------ helpers

    private static Double dbl(ResultSet rs, String column) throws SQLException {
        double v = rs.getDouble(column);
        return rs.wasNull() ? null : Math.round(v * 10) / 10.0;
    }

    private static double rate(int correct, int answered) {
        return answered == 0 ? 0 : Math.round(1000.0 * correct / answered) / 10.0;
    }
}
