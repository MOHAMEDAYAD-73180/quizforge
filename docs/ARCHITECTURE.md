# QuizForge – Architecture and design decisions

## 1. Layers

```
Browser (static HTML/CSS/JS)  ──JSON/HTTPS──►  Controller  ──►  Service  ──►  Repository  ──►  PostgreSQL
                                                   ▲               │
                                    AuthInterceptor│               └──►  Generators  ──HTTPS──►  LLM API
```

| Layer | Classes | Rule |
|---|---|---|
| Controller | `*Controller` | HTTP only: read the request, call one service method, return a DTO. No business logic. |
| Service | `AuthService`, `QuizService`, `QuizGenerationService`, `SessionService` | Business rules, validation, transactions (`@Transactional`) |
| Generator | `LlmQuizGenerator`, `RuleBasedQuizGenerator`, `GeneratedQuestionValidator`, `DuplicateDetector` | Pure logic; the AI call is hidden behind the `LlmClient` interface |
| Repository | Spring Data JPA interfaces + `StatsRepository` (JdbcTemplate) | Database access only |
| DTOs | Java `record`s in `*Dtos` classes | The API never returns JPA entities directly, so hidden fields such as `passwordHash` or the correct answers for students cannot leak by accident |

## 2. Main flows

### Generating a quiz
```mermaid
sequenceDiagram
    participant T as Teacher (browser)
    participant C as GenerationController
    participant S as QuizGenerationService
    participant AI as LlmQuizGenerator
    participant RB as RuleBasedQuizGenerator
    participant DB as PostgreSQL
    T->>C: POST /api/teacher/quizzes/generate (Bearer token)
    C->>S: generate(teacherId, request)
    S->>S: validate input (title, text 100–20000 chars, count 1–20)
    alt AI configured
        S->>AI: generate(text, count, difficulty)
        AI-->>S: questions (JSON parsed) or GenerationException
        S->>S: validate each question + remove duplicates
    end
    alt AI failed / not configured / 0 valid
        S->>RB: generate(text, count, difficulty)
        RB-->>S: fill-in-the-blank questions
        S->>S: validate + remove duplicates
    end
    S->>DB: INSERT quiz (DRAFT) + questions
    S-->>T: 201 {quiz, report}
```

### Student attempt
```mermaid
sequenceDiagram
    participant St as Student
    participant P as PublicController
    participant S as SessionService
    participant DB as PostgreSQL
    St->>P: GET /api/public/sessions/{code}
    P->>S: join(code)
    S->>DB: find session by code (must be OPEN and not past closes_at)
    S-->>St: quiz WITHOUT correct answers
    St->>P: POST /api/public/sessions/{code}/attempts {name, id, answers}
    S->>S: validate, check the questions belong to this quiz
    S->>DB: already submitted? (UNIQUE session_id + student_id)
    S->>S: score on the server
    S->>DB: INSERT attempt + answers
    S-->>St: 201 score + correct answers + explanations
```

## 3. Design decisions

| Decision | Why | Alternative considered |
|---|---|---|
| **Spring Boot monolith** serving API and frontend | One deployment, one URL, no CORS setup; enough for this load | Separate React SPA: more build tooling, two deployments |
| **Plain HTML/CSS/JS** frontend | No build step, easy to explain line by line in the defence | React/Vue |
| **Own `schema.sql`** instead of Hibernate `ddl-auto` | We control the exact tables, constraints and indexes; the same script runs on H2 and PostgreSQL | Flyway (better for many migrations, one more tool) |
| **JPA for CRUD, JdbcTemplate for statistics** | JPA removes boilerplate for simple CRUD; reports are clearer and faster in explicit SQL | JPQL for reports (harder to read for aggregations) |
| **Token auth with our own interceptor** | Small and fully understandable: random 256-bit token in a DB table, PBKDF2 hashing from the JDK | Spring Security + JWT: more powerful, but a lot of configuration to explain |
| **Students without accounts** | Like the reference platform: a code is enough for a class; less personal data | Student accounts |
| **4 fixed options per question** (`option_a`..`option_d` columns) | Simple schema and validation, same as most school quizzes | Separate `option` table (flexible count) |
| **Questions locked after the first attempt** | Changing a question later would make stored scores wrong | Versioning questions |
| **AI behind `LlmClient` interface** + OpenAI-compatible API | Swap providers by configuration; tests use a fake client | Provider SDK (vendor lock-in, extra dependency) |
| **Rule-based fallback** | The app always works, even without a key, at the rate limit, or during an outage; it also gives a baseline for comparison | Only an error message |
| **Jaccard similarity** for duplicates | No model needed, explainable, good for near-identical wording | Embeddings (catch paraphrases, but need another API) |
| **H2 locally, PostgreSQL in production** | Anyone can run the project with zero setup | Docker PostgreSQL locally |

## 4. Security measures

- Passwords: PBKDF2-HMAC-SHA256, 120 000 iterations, random 16-byte salt, constant-time comparison.
- Tokens: 32 random bytes from `SecureRandom`, expire after 7 days, deleted on logout.
- Brute force: 5 failed logins lock the e-mail for 5 minutes (HTTP 429). The same message is used for an unknown e-mail and a wrong password.
- Authorization: every teacher query includes `teacher_id`, and other teachers' data returns 404, which does not reveal that it exists.
- Students never receive correct answers before submitting, and the score is computed on the server.
- SQL injection: only parameterised queries (`?` and JPA parameters).
- XSS: the frontend escapes all user text (`esc()`) before inserting it into HTML.
- CSV injection: cells starting with `= + - @` are prefixed with `'`.
- Secrets only in environment variables, the Docker container runs as a non-root user, and errors never return stack traces.

## 5. Error handling

`GlobalExceptionHandler` turns every exception into the same JSON format (`ApiError`), with status codes 400, 401,
404, 405, 409, 410, 422, 429 and 500. Validation collects **all** field problems before answering. AI errors never
reach the user as a 500: they become a fallback with a reason in the generation report.
