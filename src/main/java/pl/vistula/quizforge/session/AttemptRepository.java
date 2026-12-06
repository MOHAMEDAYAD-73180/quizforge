package pl.vistula.quizforge.session;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    boolean existsBySessionIdAndStudentIdIgnoreCase(Long sessionId, String studentId);

    /** Number of attempts in all sessions of a quiz (used to lock editing). */
    long countBySessionQuizId(Long quizId);

    List<Attempt> findBySessionIdOrderByScoreDescSubmittedAtAsc(Long sessionId);
}
