package pl.vistula.quizforge.config;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.quizforge.auth.PasswordHasher;
import pl.vistula.quizforge.auth.Teacher;
import pl.vistula.quizforge.auth.TeacherRepository;
import pl.vistula.quizforge.quiz.Difficulty;
import pl.vistula.quizforge.quiz.GeneratorType;
import pl.vistula.quizforge.quiz.Question;
import pl.vistula.quizforge.quiz.Quiz;
import pl.vistula.quizforge.quiz.QuizRepository;
import pl.vistula.quizforge.quiz.QuizStatus;
import pl.vistula.quizforge.session.QuizSession;
import pl.vistula.quizforge.session.QuizSessionRepository;

/**
 * Creates demo data on the deployed app so the lecturer can try it at once:
 * a demo teacher (password only from the DEMO_TEACHER_PASSWORD environment variable, never in Git),
 * a published sample quiz and an open session with the access code DEMO01.
 * Does nothing if DEMO_TEACHER_PASSWORD is empty or the demo teacher already exists.
 */
@Component
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    public static final String DEMO_CODE = "DEMO01";

    private final TeacherRepository teachers;
    private final QuizRepository quizzes;
    private final QuizSessionRepository sessions;
    private final PasswordHasher hasher;
    private final String email;
    private final String password;

    public DemoDataLoader(TeacherRepository teachers, QuizRepository quizzes, QuizSessionRepository sessions,
                          PasswordHasher hasher, @Value("${app.demo.email}") String email,
                          @Value("${app.demo.password:}") String password) {
        this.teachers = teachers;
        this.quizzes = quizzes;
        this.sessions = sessions;
        this.hasher = hasher;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password == null || password.isBlank() || teachers.existsByEmailIgnoreCase(email)) {
            return;
        }
        Teacher teacher = teachers.save(new Teacher(email.toLowerCase(), "Demo Teacher", hasher.hash(password)));
        Quiz quiz = new Quiz(teacher.getId(), "REST API basics (demo)",
                "Sample quiz created at start-up for demonstration.", null, Difficulty.EASY, GeneratorType.MANUAL);
        quiz.addQuestion(new Question("Which HTTP method is normally used to create a new resource?",
                List.of("GET", "POST", "DELETE", "HEAD"), "B", "POST sends data to create a resource."));
        quiz.addQuestion(new Question("Which status code means that the resource was not found?",
                List.of("200", "201", "404", "500"), "C", "404 Not Found."));
        quiz.addQuestion(new Question("What does the 'S' in REST stand for?",
                List.of("Secure", "Server", "State", "Session"), "C", "REpresentational State Transfer."));
        quiz.addQuestion(new Question("Which format do most REST APIs use for request and response bodies?",
                List.of("CSV", "JSON", "DOCX", "PNG"), "B", "JSON is the usual format."));
        quiz.setStatus(QuizStatus.PUBLISHED);
        quiz = quizzes.save(quiz);
        if (!sessions.existsByAccessCode(DEMO_CODE)) {
            sessions.save(new QuizSession(quiz, DEMO_CODE, null));
        }
        log.info("Demo data created: teacher {} and session {}", email, DEMO_CODE);
    }
}
