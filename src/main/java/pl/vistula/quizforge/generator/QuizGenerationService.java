package pl.vistula.quizforge.generator;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.quizforge.common.ApiException;
import pl.vistula.quizforge.common.Validator;
import pl.vistula.quizforge.generator.GenerationDtos.GenerateRequest;
import pl.vistula.quizforge.generator.GenerationDtos.GenerateResponse;
import pl.vistula.quizforge.generator.GenerationDtos.GenerationReport;
import pl.vistula.quizforge.quiz.Difficulty;
import pl.vistula.quizforge.quiz.GeneratorType;
import pl.vistula.quizforge.quiz.Question;
import pl.vistula.quizforge.quiz.Quiz;
import pl.vistula.quizforge.quiz.QuizDtos.QuizDto;
import pl.vistula.quizforge.quiz.QuizRepository;

/**
 * Generates a quiz from a text and saves it as a DRAFT.
 * Pipeline: generator (AI or rule-based) -> validation -> duplicate removal -> save.
 * If the AI is not configured, times out, or returns invalid output, the rule-based generator is used
 * and the reason is reported, so the teacher always gets a result.
 */
@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);
    private static final List<String> LETTERS = List.of("A", "B", "C", "D");

    private final LlmQuizGenerator aiGenerator;
    private final RuleBasedQuizGenerator ruleGenerator;
    private final QuizRepository quizzes;

    public QuizGenerationService(LlmQuizGenerator aiGenerator, RuleBasedQuizGenerator ruleGenerator,
                                 QuizRepository quizzes) {
        this.aiGenerator = aiGenerator;
        this.ruleGenerator = ruleGenerator;
        this.quizzes = quizzes;
    }

    @Transactional
    public GenerateResponse generate(Long teacherId, GenerateRequest req) {
        new Validator()
                .required("title", req.title(), 3, 150)
                .required("sourceText", req.sourceText(), 100, 20_000)
                .range("questionCount", req.questionCount(), 1, 20)
                .throwIfInvalid();

        long start = System.currentTimeMillis();
        Difficulty difficulty = req.difficulty() == null ? Difficulty.MEDIUM : req.difficulty();
        GenerationMode mode = req.mode() == null ? GenerationMode.AI : req.mode();
        GenerationRequest genReq = new GenerationRequest(req.sourceText().trim(), req.questionCount(), difficulty);

        List<String> rejected = new ArrayList<>();
        List<GeneratedQuestion> accepted = List.of();
        int produced = 0;
        GeneratorType used = null;
        String fallbackReason = null;

        if (mode == GenerationMode.AI) {
            if (!aiGenerator.isConfigured()) {
                fallbackReason = "AI is not configured on the server (AI_API_KEY is empty)";
            } else {
                try {
                    List<GeneratedQuestion> raw = aiGenerator.generate(genReq);
                    produced = raw.size();
                    accepted = check(raw, rejected);
                    if (accepted.isEmpty()) {
                        fallbackReason = "AI returned no valid questions";
                    } else {
                        used = GeneratorType.AI;
                    }
                } catch (GenerationException e) {
                    log.warn("AI generation failed, using rule-based generator: {}", e.getMessage());
                    fallbackReason = e.getMessage();
                }
            }
        }

        if (used == null) {
            List<GeneratedQuestion> raw;
            try {
                raw = ruleGenerator.generate(genReq);
            } catch (GenerationException e) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Could not generate questions: " + e.getMessage());
            }
            produced = raw.size();
            accepted = check(raw, rejected);
            used = GeneratorType.RULE_BASED;
            if (accepted.isEmpty()) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Could not generate any question from this text. Use a longer text with complete sentences.");
            }
        }

        if (accepted.size() > req.questionCount()) {
            accepted = accepted.subList(0, req.questionCount());
        }

        Quiz quiz = new Quiz(teacherId, req.title().trim(), null, genReq.sourceText(), difficulty, used);
        for (GeneratedQuestion g : accepted) {
            quiz.addQuestion(new Question(g.text(), g.options(), LETTERS.get(g.correctIndex()), g.explanation()));
        }
        quiz = quizzes.save(quiz);

        GenerationReport report = new GenerationReport(mode, used,
                used == GeneratorType.AI ? aiGenerator.modelName() : null, fallbackReason,
                req.questionCount(), produced, accepted.size(), rejected, System.currentTimeMillis() - start);
        return new GenerateResponse(QuizDto.from(quiz, false), report);
    }

    /** Validation + duplicate removal. Problems are added to the rejected list. */
    private static List<GeneratedQuestion> check(List<GeneratedQuestion> raw, List<String> rejected) {
        GeneratedQuestionValidator.Result result = GeneratedQuestionValidator.validate(raw);
        rejected.addAll(result.rejected());
        return DuplicateDetector.removeDuplicates(result.accepted(), rejected);
    }
}
