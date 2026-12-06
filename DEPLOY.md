# Deployment guide

Free services: **GitHub** (code) → **Supabase** (PostgreSQL) → **Groq** (AI key) → **Render** (runs the app).
It takes about 30–40 minutes. This is the same flow as the marketplace assignment.

## 1. Test on your laptop
1. NetBeans → **File → Open Project** → `quizforge` → right-click → **Run**. The first run downloads libraries.
2. Open http://localhost:8080/teacher.html, create an account, generate a quiz, publish it, open a session and take it at http://localhost:8080.
3. Right-click → **Test**: all tests must pass.

> If the build fails on JDK 26: **Tools → Java Platforms** → add JDK 17 or 21 → **Project Properties → Build → Compile → Java Platform**.

## 2. GitHub
Create the public repo `quizforge` on **mohamedayad-73180**, then follow **docs/TEAMWORK.md** (branches + Pull Requests with Assil).
Do not upload `target/` or `data/`.

## 3. Database (Supabase)
1. https://supabase.com/dashboard → **New project** `quizforge-73180`, region Central EU (Frankfurt). **Save the database password.**
   - The free plan allows 2 active projects. If you already have 2, you can **reuse the marketplace project**: QuizForge's tables (`teacher`, `quiz`, `question`, ...) have different names, so they do not clash.
2. **Connect → Session pooler**, then copy the host and user:

| Render variable | Value |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://aws-0-eu-central-1.pooler.supabase.com:5432/postgres?sslmode=require&prepareThreshold=0` *(your host)* |
| `DATABASE_USERNAME` | `postgres.xxxxxxxx` |
| `DATABASE_PASSWORD` | your database password |

`prepareThreshold=0` matters: it makes the connection work through Supabase's poolers. The tables are created
automatically by `schema.sql` at the first start.

## 4. AI key (Google Gemini, free)
https://aistudio.google.com/apikey → **Create API key** → copy it. Never put it in Git.
On Render also set `AI_BASE_URL` = `https://generativelanguage.googleapis.com/v1beta/openai` and `AI_MODEL` = `gemini-3.1-flash-lite`.
(HTTP 404 in the generation report = wrong/retired model name; HTTP 503 = the model is busy, try a lighter model.)

## 5. Render
1. https://render.com → sign in with GitHub → **New + → Web Service** → repo `quizforge`.
2. **Name** `quizforge-73180` (URL `https://quizforge-cj08.onrender.com`), **Language** Docker, **Region** Frankfurt, **Instance** Free.
3. **Advanced → Health Check Path** `/api/health`.
4. **Environment variables:**
   - `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` (step 3)
   - `AI_API_KEY`, `AI_BASE_URL`, `AI_MODEL` (step 4)
   - `DEMO_TEACHER_PASSWORD`: a long password for the lecturer's demo account (optional; e-mail `demo@quizforge.local`)
5. **Create Web Service** and wait for *Your service is live* (the first build takes 5–10 minutes).
6. Check `https://quizforge-cj08.onrender.com/api/health`. It should show `"database":"UP"` and `"aiGenerator":"CONFIGURED (...)"`.

Render redeploys automatically after every merge to `main`, which is the CD part.

## 6. After it is live
1. In GitHub: **Settings → Secrets and variables → Actions → Variables → New variable** `APP_URL` = your Render URL. The *Keep-alive* workflow then checks the app daily and keeps Supabase active.
2. Optional: run `./scripts/smoke-test.sh https://quizforge-cj08.onrender.com` (Git Bash on Windows works).
3. Generate one real AI quiz, take screenshots of the **deployed** site and replace the files in `docs/screenshots/` (same names), especially `03-generation-report.png` showing **AI** and the model name.
4. In `README.md`, replace the ⚠️ URL at the top and add 2–3 real AI results to section 6.

## 7. Submit on Platon (by 2 January 2027, 23:59)
- Repository: `https://github.com/mohamedayad-73180/quizforge`
- Application: `https://quizforge-cj08.onrender.com`
- In the comment: the demo teacher e-mail and password (not in the repository).

Keep Render, Supabase and the Groq key active until the final grade. Before the defence, open the site once
and wait about 1 minute for it to wake up.
