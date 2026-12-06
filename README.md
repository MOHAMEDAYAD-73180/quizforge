# QuizForge – AI Quiz Generator

**Team Project – IT · Semester Project · Vistula University · 2026/2027**

> ### 🌐 Live application: **https://quizforge-cj08.onrender.com**
> Health check: `/api/health` · Student demo code: **DEMO01** · Repository: https://github.com/mohamedayad-73180/quizforge

| | |
|---|---|
| **Authors** | Mohamed Ayad (**73180**, GitHub `mohamedayad-73180`) · Assil Sediri (**73476**, GitHub `Assil-sediri-73476`) |
| **Track** | AI-powered application – *AI Quiz Generator* |
| **Stack** | Java 17 · Spring Boot 3.5 · Spring Data JPA + JdbcTemplate · PostgreSQL (Supabase) / H2 · HTML/CSS/JavaScript · Google Gemini API · Docker · Render · GitHub Actions |

QuizForge is an independent quiz platform inspired by [vistula.devlabs.pl](https://vistula.devlabs.pl/), with the aim of improving it.
A teacher pastes educational text. QuizForge **generates a multiple-choice quiz with an AI model**, **validates** every
question, removes **near-duplicates**, and falls back to a **rule-based generator** when the AI is unavailable.
The teacher then edits and publishes the quiz and opens a **session with an access code**. Students join without an
account, and the server scores their answers. Students see explanations, and the teacher gets **SQL-based statistics**.

---

## Contents
1. [Features](#1-features)
2. [Screenshots](#2-screenshots)
3. [Architecture](#3-architecture)
4. [Database](#4-database)
5. [REST API](#5-rest-api)
6. [AI quiz generation](#6-ai-quiz-generation)
7. [Running locally](#7-running-locally)
8. [Tests and CI/CD](#8-tests-and-cicd)
9. [Deployment](#9-deployment)
10. [Team and contributions](#10-team-and-contributions)
11. [Improvements over the reference platform](#11-improvements-over-the-reference-platform)
12. [Limitations and future work](#12-limitations-and-future-work)
13. [Use of AI tools](#13-use-of-ai-tools)

---

## 1. Features

**Teacher (login required)**
- Account registration and login: PBKDF2-hashed passwords, Bearer tokens stored in the database, and a lockout after 5 failed logins.
- **Generate a quiz from text** with 1–20 questions, difficulty EASY / MEDIUM / HARD, and the mode *AI* or *rule-based*. A generation report shows the generator used, any fallback reason, rejected questions and the time taken.
- Full **CRUD** for quizzes and questions. Each question has 4 options, one correct answer and an explanation.
- Search and filter quizzes by title and status.
- **Quality check**: near-duplicate questions, missing explanations, an option repeated in the question text, and the same correct letter used too often.
- Publish / unpublish, and **copy** a quiz. Questions are **locked** once students have answered, so results stay correct.
- **Sessions** with random 6-character access codes, an optional automatic closing time, and manual closing.
- **Results**: delete a student's attempt so they can retake the quiz; average, minimum and maximum score, score distribution, success rate per question, how often each option was chosen, the most common wrong answer, each student's answers, and **CSV export** with protection against CSV injection.
- **Dashboard**: totals, per-quiz overview, the 5 hardest questions, and **AI vs rule-based vs manual** average scores.

**Student (no account)**
- Join with code, name and student ID, then answer with a progress bar.
- Correct answers are **never sent to the browser** before submitting. Scoring happens on the server.
- After submitting, the student sees the score and the correct answer and explanation for every question.
- One attempt per student ID per session (enforced by a database `UNIQUE` constraint).

## 2. Screenshots

Screenshots of the running application (`docs/screenshots/`).

| Start page / join | Generate from text | Generation report (deployed, real AI) |
|---|---|---|
| ![](docs/screenshots/01-start-page.png) | ![](docs/screenshots/02-generate-form.png) | ![](docs/screenshots/03-generation-report.png) |
| **Quiz editor** | **Student taking a quiz** | **Student result** |
| ![](docs/screenshots/04-quiz-editor.png) | ![](docs/screenshots/05-student-taking-quiz.png) | ![](docs/screenshots/06-student-result.png) |
| **Session results** | **Dashboard** | **Quiz list** |
| ![](docs/screenshots/07-session-results.png) | ![](docs/screenshots/08-teacher-dashboard.png) | ![](docs/screenshots/09-quiz-list.png) |
| **Login** | **Mobile view** | **AI unavailable → fallback (deployed)** |
| ![](docs/screenshots/10-teacher-login.png) | ![](docs/screenshots/11-mobile-join.png) | ![](docs/screenshots/12-ai-fallback-deployed.png) |

## 3. Architecture

A layered Spring Boot monolith that serves both the REST API and the static frontend. Details, sequence diagrams and
design decisions are in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

```mermaid
flowchart LR
    B["Browser<br/>index.html · quiz.html · teacher.html<br/>(HTML/CSS/JS, fetch API)"]
    subgraph S["Spring Boot application (Render, Docker)"]
        I["AuthInterceptor<br/>Bearer token check"]
        C["REST controllers<br/>Auth · Quiz · Generation · Session · Public · Dashboard"]
        SV["Services<br/>business rules + validation"]
        G["Generators<br/>LlmQuizGenerator · RuleBasedQuizGenerator<br/>Validator · DuplicateDetector"]
        R["Repositories<br/>Spring Data JPA · JdbcTemplate (SQL statistics)"]
    end
    DB[("PostgreSQL<br/>Supabase")]
    AI["LLM API<br/>Google Gemini (OpenAI-compatible endpoint)"]
    B -- "JSON over HTTPS" --> I --> C --> SV
    SV --> G
    SV --> R --> DB
    G -- "HTTPS, API key on server only" --> AI
```

| Package | Responsibility |
|---|---|
| `auth` | Teachers, tokens, password hashing, login throttle, `AuthInterceptor` |
| `quiz` | Quiz and Question entities, CRUD, publishing, copying, quality check |
| `generator` | AI generator, rule-based generator, output validation, duplicate detection, fallback logic |
| `session` | Sessions, access codes, attempts, scoring, CSV export, public student API |
| `stats` | Hand-written SQL for results and the dashboard |
| `common` | Validation helper, error format, global exception handler, health check |
| `config` | Interceptor registration, optional demo data |

## 4. Database

The schema is our own SQL script, [`src/main/resources/schema.sql`](src/main/resources/schema.sql). It is the same
for PostgreSQL in production and H2 (PostgreSQL mode) locally, and it uses foreign keys with `ON DELETE CASCADE`,
`CHECK` constraints, a `UNIQUE (session_id, student_id)` constraint and indexes.

```mermaid
erDiagram
    TEACHER ||--o{ AUTH_TOKEN : has
    TEACHER ||--o{ QUIZ : owns
    QUIZ ||--o{ QUESTION : contains
    QUIZ ||--o{ QUIZ_SESSION : "is run in"
    QUIZ_SESSION ||--o{ ATTEMPT : receives
    ATTEMPT ||--o{ ANSWER : contains
    QUESTION ||--o{ ANSWER : "is answered in"
    TEACHER {
        bigint id PK
        varchar email UK
        varchar password_hash
    }
    QUIZ {
        bigint id PK
        bigint teacher_id FK
        varchar title
        varchar difficulty
        varchar status
        varchar generator
    }
    QUESTION {
        bigint id PK
        bigint quiz_id FK
        int sort_order
        varchar question_text
        varchar option_a_to_d
        varchar correct_option
    }
    QUIZ_SESSION {
        bigint id PK
        bigint quiz_id FK
        varchar access_code UK
        varchar status
        timestamptz closes_at
    }
    ATTEMPT {
        bigint id PK
        bigint session_id FK
        varchar student_id
        int score
        int max_score
    }
    ANSWER {
        bigint id PK
        bigint attempt_id FK
        bigint question_id FK
        varchar chosen_option
        boolean correct
    }
```

**Practical SQL** is in [`StatsRepository.java`](src/main/java/pl/vistula/quizforge/stats/StatsRepository.java).
It uses `JOIN` / `LEFT JOIN`, `GROUP BY`, `HAVING`, `AVG/MIN/MAX/COUNT/SUM`, `CASE` expressions for the score
buckets and option counts, sub-queries and `NULLIF` against division by zero. Every value is passed as a `?`
parameter, never by string concatenation. Example, the per-question statistics:

```sql
SELECT q.id, q.sort_order, q.question_text, q.correct_option,
       COUNT(a.id)                                              AS answered,
       COALESCE(SUM(CASE WHEN a.correct THEN 1 ELSE 0 END), 0)  AS correct,
       COALESCE(SUM(CASE WHEN a.chosen_option = 'A' THEN 1 ELSE 0 END), 0) AS chose_a  -- ... B, C, D
FROM question q
LEFT JOIN answer a
       ON a.question_id = q.id
      AND a.attempt_id IN (SELECT t.id FROM attempt t WHERE t.session_id = ?)
WHERE q.quiz_id = ?
GROUP BY q.id, q.sort_order, q.question_text, q.correct_option
ORDER BY q.sort_order;
```

## 5. REST API

All bodies are JSON. Teacher endpoints need the header `Authorization: Bearer <token>`.
Ready-to-run examples are in [`api-tests.http`](api-tests.http).

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| GET | `/api/health` | – | App, database and AI status |
| POST | `/api/auth/register` | – | Create teacher → `{token, teacher}` |
| POST | `/api/auth/login` | – | Log in → `{token, teacher}` |
| POST | `/api/auth/logout` | ✔ | Delete the token |
| GET | `/api/auth/me` | ✔ | Current teacher |
| GET | `/api/teacher/quizzes?status=&search=` | ✔ | List and filter my quizzes |
| POST | `/api/teacher/quizzes` | ✔ | Create an empty quiz |
| GET / PUT / DELETE | `/api/teacher/quizzes/{id}` | ✔ | Read / update / delete a quiz |
| POST | `/api/teacher/quizzes/generate` | ✔ | **Generate a quiz from text** (AI or rule-based) |
| POST | `/api/teacher/quizzes/{id}/questions` | ✔ | Add a question |
| PUT / DELETE | `/api/teacher/quizzes/{id}/questions/{qid}` | ✔ | Update / delete a question |
| POST | `/api/teacher/quizzes/{id}/publish` · `/unpublish` · `/copy` | ✔ | Change status / copy |
| GET | `/api/teacher/quizzes/{id}/quality` | ✔ | Quality report |
| POST | `/api/teacher/quizzes/{id}/sessions` | ✔ | Open a session → access code |
| GET | `/api/teacher/sessions` | ✔ | My sessions |
| POST | `/api/teacher/sessions/{id}/close` | ✔ | Close a session |
| DELETE | `/api/teacher/sessions/{id}` | ✔ | Delete a session and its results |
| GET | `/api/teacher/sessions/{id}/results` | ✔ | Statistics + attempts |
| GET | `/api/teacher/sessions/{id}/attempts/{aid}` | ✔ | One student's answers |
| DELETE | `/api/teacher/sessions/{id}/attempts/{aid}` | ✔ | Delete a student's attempt (the student can retake the quiz) |
| GET | `/api/teacher/sessions/{id}/results.csv` | ✔ | CSV export |
| GET | `/api/teacher/dashboard` | ✔ | Dashboard statistics |
| GET | `/api/public/sessions/{code}` | – | Student: quiz **without** correct answers |
| POST | `/api/public/sessions/{code}/attempts` | – | Student: submit answers → score and explanations |

**Example: generate a quiz** (shortened response)
```http
POST /api/teacher/quizzes/generate
Authorization: Bearer 3f9c…
Content-Type: application/json

{ "title": "Photosynthesis", "sourceText": "Photosynthesis is the process…", "questionCount": 5,
  "difficulty": "MEDIUM", "mode": "AI" }
```
```json
{ "quiz": { "id": 7, "status": "DRAFT", "generator": "AI", "questions": [ { "id": 31, "number": 1,
    "text": "Where does photosynthesis mainly take place?",
    "options": ["Chloroplasts", "Mitochondria", "Nucleus", "Ribosomes"], "correctOption": "A",
    "explanation": "The text says it takes place mainly in the chloroplasts." } ] },
  "report": { "requestedMode": "AI", "generatorUsed": "AI", "model": "llama-3.3-70b-versatile",
    "fallbackReason": null, "requested": 5, "produced": 6, "accepted": 5,
    "rejected": ["Duplicate removed: \"Which gas is released in the light reactions?\""], "durationMs": 2140 } }
```

**Example: student submits**
```http
POST /api/public/sessions/KQUGRF/attempts
{ "studentName": "Anna Kowalska", "studentId": "73001",
  "answers": [ { "questionId": 31, "option": "A" }, { "questionId": 32, "option": "C" } ] }
```

**Errors** always have the same format and the right status code:
`400` validation (with a list of all problems), `401` login required, `404` not found (also for other teachers' data),
`409` conflict (duplicate e-mail, second attempt, locked quiz), `410` session closed, `422` text too poor to generate
from, `429` too many failed logins.
```json
{ "timestamp": "2026-12-06T13:02:39Z", "status": 400, "error": "Bad Request", "message": "Validation failed",
  "details": ["title must be between 3 and 150 characters", "questionCount must be between 1 and 20"],
  "path": "/api/teacher/quizzes/generate" }
```

## 6. AI quiz generation

**Pipeline:** `generator → validation → duplicate removal → save as DRAFT → teacher reviews`

| Item | Choice |
|---|---|
| Model / runtime | **Google Gemini `gemini-3.1-flash-lite`** (free tier) through Gemini's OpenAI-compatible endpoint. Any OpenAI-compatible provider works by changing `AI_BASE_URL` and `AI_MODEL` only (Groq, OpenRouter, local Ollama); the code default is Groq. |
| Structured output | The prompt fixes a JSON schema `{"questions":[{question, options[4], correctIndex, explanation}]}`, and the request uses `response_format: json_object` with `temperature 0.3`. |
| Settings | question count (1–20) and difficulty, each difficulty with its own instructions in the prompt |
| Validation | text 10–500 characters, exactly 4 non-empty **distinct** options, each ≤ 200 characters, `correctIndex` 0–3. Invalid questions are rejected and listed in the report. |
| Duplicates | Jaccard similarity of content words ≥ 0.75 (`DuplicateDetector`) |
| Failure handling | no API key, HTTP error, HTTP 429, **timeout (40 s)**, no JSON, malformed JSON or 0 valid questions all lead to the **rule-based generator**, with the reason shown to the teacher |
| Security | the API key is only in a server environment variable and never in Git or the browser. Only the teacher's text is sent. |
| Rule-based baseline | deterministic fill-in-the-blank: key term per sentence (names, numbers, acronyms, long terms), with distractors from other sentences that are similar for HARD and random for EASY |
| Tests | the AI is replaced by a **fake `LlmClient`** (deterministic mock) in `LlmQuizGeneratorTest`, so tests need no network |

**Evaluation.** Rows marked *deployed* were observed on the public deployment with the real Gemini API; the others were checked locally with a test server that imitates the AI API.

| Case | AI generator | Rule-based generator |
|---|---|---|
| Valid JSON with 6 questions (1 too short, 1 with repeated options, 1 near-duplicate) | 3 accepted, 3 rejected with reasons | – |
| Malformed JSON / HTTP 500 / timeout | fallback, quiz still created | 5 of 5 valid |
| *deployed:* `gemini-3.1-flash-lite`, photosynthesis text, 5 questions, MEDIUM | **5 of 5 accepted**, 0 rejected, 5.2 s | – |
| *deployed:* wrong model name (`gemini-2.5-flash`, retired) | HTTP 404 → fallback with reason shown | 5 of 5 valid, 0.7 s |
| *deployed:* model overloaded (`gemini-3.8-flash`, free tier) | HTTP 503 → fallback with reason shown | 5 of 5 valid |
| Question style | real comprehension questions with explanations | "Fill in the blank" questions from single sentences |
| Very short or list-like text | may invent facts (the prompt forbids it, and the teacher reviews) | refuses with `422`, needs ≥ 4 key terms |
| Repeatability | not deterministic | same text always gives the same quiz |

The dashboard compares the average student score for AI, rule-based and manual quizzes. A much higher score
suggests the questions are too easy.

## 7. Running locally

**Requirements:** JDK 17 or newer (tested with 17 and 21) and Maven 3.9 (built into NetBeans/IntelliJ). Nothing else:
the local database is an H2 file in `./data`.

**NetBeans:** *File → Open Project →* choose the `quizforge` folder, then right-click the project → **Run**. Open http://localhost:8080.

**Command line:**
```bash
git clone https://github.com/mohamedayad-73180/quizforge.git
cd quizforge
mvn spring-boot:run            # or: mvn package && java -jar target/quizforge.jar
```

| Page | URL |
|---|---|
| Student start page | http://localhost:8080/ |
| Teacher panel | http://localhost:8080/teacher.html (create an account on the *Create teacher account* tab) |
| Health | http://localhost:8080/api/health |

**Optional environment variables** (see [`.env.example`](.env.example)):

| Variable | Purpose | Default |
|---|---|---|
| `AI_API_KEY` | AI provider key (Gemini: https://aistudio.google.com/apikey, or Groq). Empty means rule-based only. | empty |
| `AI_BASE_URL`, `AI_MODEL`, `AI_TIMEOUT_SECONDS` | Another provider or model | Groq, llama-3.3-70b-versatile, 40 |
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | PostgreSQL instead of H2 | H2 file |
| `DEMO_TEACHER_PASSWORD` (+ `DEMO_TEACHER_EMAIL`) | Creates a demo teacher, a sample quiz and session **DEMO01** | off |
| `PORT` | HTTP port | 8080 |

Windows PowerShell example: `$env:AI_API_KEY="gsk_..."; mvn spring-boot:run`

## 8. Tests and CI/CD

```bash
mvn test                                   # 29 JUnit tests
./scripts/smoke-test.sh                    # 17 HTTP checks against a running app
./scripts/smoke-test.sh https://quizforge-cj08.onrender.com   # same checks against the deployment
```

| Test class | What it checks |
|---|---|
| `RuleBasedQuizGeneratorTest` | question count, 4 distinct options, answer hidden, determinism, short text refused |
| `GeneratedQuestionValidatorTest` | valid output accepted; wrong option count, duplicated options, bad index, empty option rejected |
| `DuplicateDetectorTest` | similar vs different questions, duplicate removal, pair report |
| `LlmQuizGeneratorTest` | JSON in code fences, prompt content, malformed JSON, missing fields (with a fake LLM) |
| `PasswordHasherTest` | hash/verify, random salt |
| `CsvExporterTest` | quoting, formula-injection protection |
| `QuizForgeApiIntegrationTest` | starts the app on a random port and checks the **full flow over HTTP**: auth, 401/404/409/410, generation fallback, no answer leak, scoring, SQL statistics, locking, CRUD |

**GitHub Actions** ([`.github/workflows`](.github/workflows)):
- `ci.yml` runs on every push and Pull Request. It runs `mvn verify` (all tests), then builds the jar, starts it against a **real PostgreSQL 16** container and runs the smoke test.
- `keep-alive.yml` calls `/api/health` once a day, so the free Supabase database is not paused and the deployment is checked until grading.
- **CD:** Render rebuilds and redeploys automatically from the Dockerfile on every push to `main`.

## 9. Deployment

| Part | Service (free) |
|---|---|
| Application | **Render** Web Service (Docker) → **https://quizforge-cj08.onrender.com** |
| Database | **Supabase** PostgreSQL (Session pooler) |
| AI | **Google Gemini** API, model `gemini-3.1-flash-lite` (free key from Google AI Studio) |

Step-by-step instructions are in **[DEPLOY.md](DEPLOY.md)**. Secrets are set only as Render environment variables.

**Access for the lecturer:** the lecturer can create an account on the *Create teacher account* tab, or use the
demo teacher account. The demo password is not in this repository; it is sent privately with the Platon submission.
Students can try the code **DEMO01** without an account.

> Free Render services sleep after 15 minutes without visitors. The first request can take up to a minute,
> and then the app works normally.

## 10. Team and contributions

Changes are made on feature branches and merged through Pull Requests reviewed by the other team member
(see *Pull requests* and *Insights → Contributors* on GitHub).

| Member | Main contributions |
|---|---|
| **Mohamed Ayad (73180)** | Application code: backend (Spring Boot REST API, authentication, quiz CRUD, sessions and scoring), AI generator with output validation, duplicate detection and rule-based fallback, SQL statistics and dashboard, frontend (student and teacher pages); automated tests; Dockerfile and GitHub Actions CI; deployment on Render + Supabase + Gemini; documentation. PRs: [#1](https://github.com/mohamedayad-73180/quizforge/pull/1) (reviewed and merged by Assil) |
| **Assil Sediri (73476)** | Feature **"teacher can delete a student's attempt"** so the student can retake the quiz: service method with ownership checks, `DELETE /api/teacher/sessions/{id}/attempts/{attemptId}` endpoint, Delete button on the results page, integration test. PR [#2](https://github.com/mohamedayad-73180/quizforge/pull/2) (reviewed and merged by Mohamed). Code review of PR #1 |
| **Both** | Requirements and API design, README and architecture documentation, testing on the deployed app, screenshots |

Both members can explain, run and change every part of the application.

## 11. Improvements over the reference platform

- Quizzes are **generated from any text**, with a choice of question count and difficulty.
- **Validation and duplicate detection** of generated questions, with a transparent report.
- A **fallback generator**, so the platform works even without AI.
- A **quality check** before publishing.
- **Session codes** with an automatic closing time, and one attempt per student.
- **Explanations** for every question after submitting.
- **Teacher analytics**: distribution, hardest questions, most common wrong answer, AI vs rule-based comparison, CSV export.

## 12. Limitations and future work

- The AI can still produce a factually wrong question that passes validation. This is why generated quizzes start as **DRAFT** and need teacher review.
- Rule-based questions are only fill-in-the-blank, and their quality depends on well-formed sentences.
- The duplicate check compares words, not meaning; embeddings would also catch paraphrases.
- Login throttling is in memory, so it resets after a restart.
- Free hosting is slow to wake up, and the free Gemini tier has rate limits and busy periods (HTTP 429/503 → fallback). A short automatic retry would reduce fallbacks.
- Ideas: question shuffling per student, time limits per quiz, a question bank shared between quizzes, embeddings-based duplicate detection, teacher accounts with roles.

## 13. Use of AI tools

AI assistants were used to help prepare parts of the code and documentation, as the course rules allow. Every part was
reviewed, run and tested by the team. Both members understand the code and can modify it independently.
