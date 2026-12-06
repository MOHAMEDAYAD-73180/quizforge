package pl.vistula.quizforge.quiz;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    /** Spring Data builds the SQL from the method name: WHERE teacher_id = ? ORDER BY updated_at DESC. */
    List<Quiz> findByTeacherIdOrderByUpdatedAtDesc(Long teacherId);

    Optional<Quiz> findByIdAndTeacherId(Long id, Long teacherId);
}
