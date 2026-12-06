package pl.vistula.quizforge.auth;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AuthTokenRepository extends JpaRepository<AuthToken, String> {

    @Modifying
    @Transactional
    @Query("DELETE FROM AuthToken t WHERE t.expiresAt < :now")
    int deleteExpired(Instant now);
}
