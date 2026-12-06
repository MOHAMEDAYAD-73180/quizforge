# Teamwork plan: branches, commits and Pull Requests

The grading requires **evidence of collaboration through Git commits and Pull Requests**. Each person commits
**their own** part from **their own** GitHub account, and the other person reviews and merges it.

- Repository: `mohamedayad-73180/quizforge` (public). Assil is added under *Settings → Collaborators*.
- Rule: nobody pushes directly to `main` after PR 1. Every change goes through a branch → Pull Request → review by the other person → merge.
- Commit messages: short and in the imperative, e.g. `Add session results SQL`.

| PR | Branch | Author | Files | Reviewer |
|---|---|---|---|---|
| 1 | `main` (first push) | Mohamed | `pom.xml`, `.gitignore`, `application.properties`, `schema.sql`, `QuizForgeApplication.java`, `common/*`, `config/WebConfig.java` | – |
| 2 | `feature/auth` | Mohamed | `auth/*` | Assil |
| 3 | `feature/quiz-crud` | Assil | `quiz/*` | Mohamed |
| 4 | `feature/sessions` | Assil | `session/*`, `stats/*` | Mohamed |
| 5 | `feature/ai-generator` | Mohamed | `generator/*` (except `RuleBasedQuizGenerator`), `common/HealthController.java` | Assil |
| 6 | `feature/rule-based-generator` | Assil | `generator/RuleBasedQuizGenerator.java`, `generator/TextUtils.java` | Mohamed |
| 7 | `feature/student-ui` | Assil | `static/index.html`, `static/quiz.html`, `static/js/student.js`, `static/js/api.js`, `static/css/style.css`, `static/favicon.svg` | Mohamed |
| 8 | `feature/teacher-ui` | Mohamed | `static/teacher.html`, `static/js/teacher.js` | Assil |
| 9 | `feature/tests` | Assil | `src/test/**`, `api-tests.http`, `scripts/smoke-test.sh` | Mohamed |
| 10 | `feature/deploy-ci` | Mohamed | `Dockerfile`, `.dockerignore`, `.github/workflows/*`, `.env.example`, `config/DemoDataLoader.java`, `DEPLOY.md` | Assil |
| 11 | `docs/readme` | both | `README.md`, `docs/*` | the other one |

> PR 1 alone does not compile fully until PR 2–6 are merged (the health check uses the generator), so
> CI goes green from PR 6 onwards. That is normal for a project built in steps.

## Commands for one PR (example: Assil, PR 3)

```bash
git clone https://github.com/mohamedayad-73180/quizforge.git
cd quizforge
git checkout -b feature/quiz-crud
# copy the files of this PR into the right folders
git add src/main/java/pl/vistula/quizforge/quiz
git commit -m "Add quiz and question CRUD"
git push -u origin feature/quiz-crud
```
Then on GitHub: **Compare & pull request** → describe what it does → *Reviewers*: the other person → **Create**.
The reviewer opens *Files changed*, adds at least one comment or question, then **Approve** and **Merge**.
After a merge, everyone runs `git checkout main && git pull`.

## Before the defence

Each person should be able to do, without AI:
- explain any class and the path of a request from the browser to the database,
- run the tests, and add a field (e.g. `timeLimitMinutes` on a quiz: `schema.sql` → entity → DTO → service → UI),
- change an endpoint or an SQL query in `StatsRepository` and verify the result in the browser or with `api-tests.http`,
- show `git log`, create a branch, open a PR and resolve a simple merge conflict.
