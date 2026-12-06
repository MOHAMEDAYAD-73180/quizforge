package pl.vistula.quizforge.session;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizSessionRepository extends JpaRepository<QuizSession, Long> {

    Optional<QuizSession> findByAccessCode(String accessCode);

    boolean existsByAccessCode(String accessCode);

    /** quiz.teacherId = ?  (Spring Data follows the "quiz" relation) */
    List<QuizSession> findByQuizTeacherIdOrderByCreatedAtDesc(Long teacherId);

    Optional<QuizSession> findByIdAndQuizTeacherId(Long id, Long teacherId);

    boolean existsByQuizIdAndStatus(Long quizId, SessionStatus status);
}
