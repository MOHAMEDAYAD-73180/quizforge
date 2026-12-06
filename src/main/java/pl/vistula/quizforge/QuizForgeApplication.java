package pl.vistula.quizforge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * QuizForge - AI Quiz Generator.
 * Teachers paste educational text, generate a quiz (AI or rule-based), edit it,
 * open a session with an access code; students join with the code and take the quiz.
 */
@SpringBootApplication
public class QuizForgeApplication {
    public static void main(String[] args) {
        SpringApplication.run(QuizForgeApplication.class, args);
    }
}
