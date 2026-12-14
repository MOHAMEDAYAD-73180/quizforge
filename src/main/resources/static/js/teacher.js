// Teacher panel: login, dashboard, quizzes, generator, editor, sessions and results.
// Simple hash router: #dashboard, #quizzes, #generate, #quiz/12, #sessions, #session/5

(() => {
  const view = $('#view');
  const viewMsg = $('#view-msg');
  let teacher = null;

  // ======================================================= auth

  document.querySelectorAll('[data-auth]').forEach(btn => btn.addEventListener('click', () => {
    document.querySelectorAll('[data-auth]').forEach(b => b.classList.toggle('active', b === btn));
    $('#login-form').classList.toggle('hidden', btn.dataset.auth !== 'login');
    $('#register-form').classList.toggle('hidden', btn.dataset.auth !== 'register');
    $('#auth-msg').innerHTML = '';
  }));

  $('#login-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const r = await Api.post('/api/auth/login', { email: $('#login-email').value, password: $('#login-password').value });
      loggedIn(r);
    } catch (err) { showError($('#auth-msg'), err); }
  });

  $('#register-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const r = await Api.post('/api/auth/register', {
        displayName: $('#reg-name').value, email: $('#reg-email').value, password: $('#reg-password').value });
      loggedIn(r);
    } catch (err) { showError($('#auth-msg'), err); }
  });

  $('#logout-btn').addEventListener('click', async () => {
    try { await Api.post('/api/auth/logout'); } catch (e) { /* token may already be invalid */ }
    Api.setToken(null);
    teacher = null;
    showAuth();
  });

  function loggedIn(r) {
    Api.setToken(r.token);
    teacher = r.teacher;
    startApp();
  }

  function showAuth() {
    // always start on the "Log in" tab (it may still show "Create account" from before)
    document.querySelector('[data-auth="login"]').click();
    $('#auth').classList.remove('hidden');
    $('#view').classList.add('hidden');
    $('#nav').classList.add('hidden');
    $('#nav-public').classList.remove('hidden');
    viewMsg.innerHTML = '';
  }

  function startApp() {
    $('#auth').classList.add('hidden');
    $('#view').classList.remove('hidden');
    $('#nav').classList.remove('hidden');
    $('#nav-public').classList.add('hidden');
    $('#who').textContent = teacher.displayName;
    if (!location.hash) location.hash = '#dashboard';
    else route();
  }

  async function init() {
    if (!Api.getToken()) return showAuth();
    try {
      teacher = await Api.get('/api/auth/me');
      startApp();
    } catch (e) {
      Api.setToken(null);
      showAuth();
    }
  }

  // ======================================================= router

  // Every navigation gets a number. A page that finishes loading after the user has
  // already moved to another page is ignored, so it cannot break or replace the new page.
  let routeVersion = 0;

  window.addEventListener('hashchange', route);

  function route() {
    if (!teacher) return;
    viewMsg.innerHTML = '';
    const [name, id] = location.hash.replace('#', '').split('/');
    document.querySelectorAll('#nav a').forEach(a => {
      const v = a.dataset.view;
      a.classList.toggle('active', v === name || (v === 'quizzes' && name === 'quiz') || (v === 'sessions' && name === 'session'));
    });
    const handlers = { dashboard, quizzes, generate, quiz: () => editor(id), sessions, session: () => results(id) };
    const version = ++routeVersion;
    (handlers[name] || dashboard)().catch(err => { if (version === routeVersion) handleError(err); });
  }

  function handleError(err) {
    if (err && err.status === 401) { Api.setToken(null); teacher = null; showAuth(); return; }
    showError(viewMsg, err);
  }

  function loading() { view.innerHTML = '<div class="card empty"><span class="spinner"></span> Loading…</div>'; }

  // ======================================================= dashboard

  async function dashboard() {
    loading();
    const v = routeVersion;
    const d = await Api.get('/api/teacher/dashboard');
    if (v !== routeVersion) return;
    view.innerHTML = `
      <h1>Hello, ${esc(teacher.displayName)}</h1>
      <div class="grid-4">
        ${stat(d.quizzes, 'quizzes (' + d.publishedQuizzes + ' published)')}
        ${stat(d.sessions, 'sessions (' + d.openSessions + ' open now)')}
        ${stat(d.attempts, 'student attempts')}
        ${stat(fmtPct(d.averagePercent), 'average score')}
      </div>
      <div class="grid-2" style="margin-top:20px">
        <div class="card">
          <h3>Quizzes</h3>
          ${d.quizOverview.length === 0 ? '<p class="empty">No quizzes yet. <a href="#generate">Generate your first quiz</a>.</p>' : `
          <table><tr><th>Quiz</th><th>Sessions</th><th>Attempts</th><th>Average</th></tr>
            ${d.quizOverview.map(q => `<tr class="clickable" data-href="#quiz/${q.quizId}">
              <td>${esc(q.title)} <span class="badge ${q.generator}">${q.generator.replace('_', '-')}</span></td>
              <td>${q.sessions}</td><td>${q.attempts}</td><td>${fmtPct(q.averagePercent)}</td></tr>`).join('')}
          </table>`}
        </div>
        <div class="card">
          <h3>Hardest questions</h3>
          ${d.hardestQuestions.length === 0 ? '<p class="empty">No student answers yet.</p>' : `
          <table><tr><th>Question</th><th>Answered</th><th>Correct</th></tr>
            ${d.hardestQuestions.map(h => `<tr><td><span class="muted small">${esc(h.quizTitle)} · Q${h.number}</span><br>${esc(h.text)}</td>
              <td>${h.answered}</td><td>${rateBar(h.successRate)}</td></tr>`).join('')}
          </table>`}
        </div>
      </div>
      <div class="card">
        <h3>AI vs rule-based vs manual quizzes</h3>
        <p class="small muted">Average student score per question source. A much higher score can mean the questions are too easy.</p>
        <table><tr><th>Generator</th><th>Quizzes</th><th>Attempts</th><th>Average score</th></tr>
          ${d.generators.map(g => `<tr><td><span class="badge ${g.generator}">${g.generator.replace('_', '-')}</span></td>
            <td>${g.quizzes}</td><td>${g.attempts}</td><td>${fmtPct(g.averagePercent)}</td></tr>`).join('')
            || '<tr><td colspan="4" class="muted">No data yet</td></tr>'}
        </table>
      </div>`;
    bindRowLinks();
  }

  function stat(value, label) {
    return `<div class="stat"><div class="value">${esc(value)}</div><div class="label">${esc(label)}</div></div>`;
  }

  function rateBar(rate) {
    const cls = rate >= 70 ? 'good' : (rate < 40 ? 'bad' : '');
    return `<div class="row" style="flex-wrap:nowrap"><div class="bar ${cls}" style="flex:1"><span style="width:${rate}%"></span></div><b class="small">${rate}%</b></div>`;
  }

  function bindRowLinks() {
    view.querySelectorAll('tr[data-href]').forEach(tr => tr.addEventListener('click', () => { location.hash = tr.dataset.href; }));
  }

  // ======================================================= quiz list

  async function quizzes() {
    view.innerHTML = `
      <div class="row between"><h1>Quizzes</h1>
        <div class="row"><a class="btn primary" href="#generate">✨ Generate from text</a>
        <button class="secondary" id="new-quiz">+ Empty quiz</button></div></div>
      <div class="card">
        <div class="row">
          <input id="search" type="text" placeholder="Search by title…" style="max-width:320px">
          <select id="status" style="max-width:180px">
            <option value="">All statuses</option><option value="DRAFT">Draft</option><option value="PUBLISHED">Published</option>
          </select>
        </div>
        <div id="quiz-table" style="margin-top:14px"></div>
      </div>`;
    const load = async () => {
      const qs = new URLSearchParams();
      if ($('#search').value.trim()) qs.set('search', $('#search').value.trim());
      if ($('#status').value) qs.set('status', $('#status').value);
      const v = routeVersion;
      const list = await Api.get('/api/teacher/quizzes?' + qs);
      if (v !== routeVersion) return;
      $('#quiz-table').innerHTML = list.length === 0 ? '<p class="empty">No quizzes found.</p>' : `
        <table><tr><th>Title</th><th>Status</th><th>Source</th><th>Difficulty</th><th>Questions</th><th>Updated</th></tr>
        ${list.map(q => `<tr class="clickable" data-href="#quiz/${q.id}">
          <td><b>${esc(q.title)}</b>${q.description ? '<br><span class="small muted">' + esc(q.description) + '</span>' : ''}</td>
          <td><span class="badge ${q.status}">${q.status}</span></td>
          <td><span class="badge ${q.generator}">${q.generator.replace('_', '-')}</span></td>
          <td><span class="badge ${q.difficulty}">${q.difficulty}</span></td>
          <td>${q.questionCount}</td><td class="small muted">${fmtDate(q.updatedAt)}</td></tr>`).join('')}
        </table>`;
      bindRowLinks();
    };
    let timer;
    $('#search').addEventListener('input', () => { clearTimeout(timer); timer = setTimeout(() => load().catch(handleError), 250); });
    $('#status').addEventListener('change', () => load().catch(handleError));
    $('#new-quiz').addEventListener('click', async () => {
      const title = prompt('Title of the new quiz:');
      if (!title) return;
      try {
        const q = await Api.post('/api/teacher/quizzes', { title, difficulty: 'MEDIUM' });
        location.hash = '#quiz/' + q.id;
      } catch (err) { handleError(err); }
    });
    await load();
  }

  // ======================================================= generator

  async function generate() {
    view.innerHTML = `
      <h1>Generate a quiz from text</h1>
      <div class="card">
        <form id="gen-form">
          <label for="g-title">Quiz title</label>
          <input id="g-title" type="text" maxlength="150" required placeholder="e.g. Photosynthesis – lecture 3">
          <label for="g-text">Educational text <span class="muted small" id="g-count">(0 characters, min. 100)</span></label>
          <textarea id="g-text" style="min-height:220px" maxlength="20000" required
            placeholder="Paste a lecture fragment, an article or your notes here…"></textarea>
          <div class="grid-4">
            <div><label for="g-n">Number of questions</label><input id="g-n" type="number" min="1" max="20" value="5"></div>
            <div><label for="g-diff">Difficulty</label>
              <select id="g-diff"><option>EASY</option><option selected>MEDIUM</option><option>HARD</option></select></div>
            <div><label for="g-mode">Generator</label>
              <select id="g-mode"><option value="AI">AI (falls back to rule-based)</option><option value="RULE_BASED">Rule-based only</option></select></div>
            <div style="display:flex;align-items:flex-end"><button class="primary block" id="g-btn" type="submit" style="margin:0">Generate quiz</button></div>
          </div>
        </form>
        <div id="gen-msg"></div>
      </div>
      <div id="gen-result"></div>`;
    $('#g-text').addEventListener('input', () => {
      $('#g-count').textContent = '(' + $('#g-text').value.length + ' characters, min. 100)';
    });
    $('#gen-form').addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = $('#g-btn');
      btn.disabled = true;
      btn.innerHTML = '<span class="spinner"></span> Generating…';
      $('#gen-msg').innerHTML = '';
      try {
        const r = await Api.post('/api/teacher/quizzes/generate', {
          title: $('#g-title').value, sourceText: $('#g-text').value, questionCount: Number($('#g-n').value),
          difficulty: $('#g-diff').value, mode: $('#g-mode').value });
        showReport(r);
      } catch (err) {
        showError($('#gen-msg'), err);
      } finally {
        btn.disabled = false;
        btn.textContent = 'Generate quiz';
      }
    });
  }

  function showReport(r) {
    const rep = r.report;
    $('#gen-result').innerHTML = `
      <div class="card">
        <div class="row between"><h3 style="margin:0">Generation report</h3>
          <a class="btn primary" href="#quiz/${r.quiz.id}">Review and edit the quiz →</a></div>
        ${rep.fallbackReason ? `<div class="alert info">AI was not used: ${esc(rep.fallbackReason)}. The rule-based generator created the questions instead.</div>` : ''}
        <table>
          <tr><td>Generator used</td><td><span class="badge ${rep.generatorUsed}">${rep.generatorUsed.replace('_', '-')}</span> ${rep.model ? esc(rep.model) : ''}</td></tr>
          <tr><td>Questions requested / produced / accepted</td><td>${rep.requested} / ${rep.produced} / <b>${rep.accepted}</b></td></tr>
          <tr><td>Time</td><td>${(rep.durationMs / 1000).toFixed(1)} s</td></tr>
          <tr><td>Rejected by validation</td><td>${rep.rejected.length === 0 ? 'none' : '<ul>' + rep.rejected.map(x => '<li>' + esc(x) + '</li>').join('') + '</ul>'}</td></tr>
        </table>
      </div>
      <div class="card"><h3>Preview</h3>${r.quiz.questions.map(questionPreview).join('')}</div>`;
  }

  function questionPreview(q) {
    return `<div class="q-item"><b>${q.number}. ${esc(q.text)}</b>
      <ol type="A">${q.options.map((o, i) => `<li class="${LETTERS[i] === q.correctOption ? 'correct' : ''}">${esc(o)}</li>`).join('')}</ol>
      ${q.explanation ? `<div class="explanation">${esc(q.explanation)}</div>` : ''}</div>`;
  }

  // ======================================================= quiz editor

  async function editor(id) {
    loading();
    const v = routeVersion;
    const quiz = await Api.get('/api/teacher/quizzes/' + id);
    if (v !== routeVersion) return;
    renderEditor(quiz);
  }

  function renderEditor(quiz) {
    const published = quiz.status === 'PUBLISHED';
    view.innerHTML = `
      <div class="row between">
        <div><a href="#quizzes" class="small">← All quizzes</a><h1 style="margin:4px 0">${esc(quiz.title)}</h1>
          <span class="badge ${quiz.status}">${quiz.status}</span> <span class="badge ${quiz.generator}">${quiz.generator.replace('_', '-')}</span>
          <span class="badge ${quiz.difficulty}">${quiz.difficulty}</span></div>
        <div class="row">
          ${published ? `<button class="primary" id="open-session">▶ Open session</button><button class="secondary" id="unpublish">Unpublish</button>`
                      : `<button class="primary" id="publish">Publish</button>`}
          <button class="secondary" id="quality">Quality check</button>
          <button class="secondary" id="copy">Copy</button>
          <button class="danger" id="delete">Delete</button>
        </div>
      </div>
      <div id="editor-msg"></div>
      ${quiz.locked ? '<div class="alert info">Students have already answered this quiz, so its questions are locked. Use <b>Copy</b> to make a changeable version.</div>' : ''}
      <div class="card">
        <h3>Details</h3>
        <div class="grid-2">
          <div><label for="e-title">Title</label><input id="e-title" type="text" maxlength="150" value="${esc(quiz.title)}"></div>
          <div><label for="e-diff">Difficulty</label><select id="e-diff">
            ${['EASY', 'MEDIUM', 'HARD'].map(d => `<option ${d === quiz.difficulty ? 'selected' : ''}>${d}</option>`).join('')}</select></div>
        </div>
        <label for="e-desc">Description (shown to students)</label>
        <input id="e-desc" type="text" maxlength="1000" value="${esc(quiz.description || '')}">
        <div class="row" style="margin-top:12px"><button id="save-meta">Save details</button></div>
      </div>
      <div id="quality-box"></div>
      <div class="card">
        <div class="row between"><h3 style="margin:0">Questions (${quiz.questions.length})</h3>
          ${quiz.locked ? '' : '<button class="secondary" id="add-q">+ Add question</button>'}</div>
        <div id="q-form-box"></div>
        <div id="q-list" style="margin-top:12px">
          ${quiz.questions.length === 0 ? '<p class="empty">No questions yet.</p>' : quiz.questions.map(q => `
            <div class="q-item">
              <div class="row between" style="flex-wrap:nowrap;align-items:flex-start">
                <b>${q.number}. ${esc(q.text)}</b>
                ${quiz.locked ? '' : `<div class="row" style="flex-wrap:nowrap"><button class="sm secondary" data-edit="${q.id}">Edit</button>
                <button class="sm danger" data-del="${q.id}">Delete</button></div>`}
              </div>
              <ol type="A">${q.options.map((o, i) => `<li class="${LETTERS[i] === q.correctOption ? 'correct' : ''}">${esc(o)}</li>`).join('')}</ol>
              ${q.explanation ? `<div class="explanation">${esc(q.explanation)}</div>` : ''}
            </div>`).join('')}
        </div>
      </div>
      ${quiz.sourceText ? `<details class="card"><summary><b>Source text</b></summary><p class="small" style="white-space:pre-wrap">${esc(quiz.sourceText)}</p></details>` : ''}`;

    const msg = $('#editor-msg');
    const act = async (fn, okText) => {
      try {
        const updated = await fn();
        if (updated && updated.id) renderEditor(updated);
        if (okText) showOk($('#editor-msg'), okText);
      } catch (err) { showError($('#editor-msg'), err); }
    };

    $('#save-meta').addEventListener('click', () => act(() => Api.put('/api/teacher/quizzes/' + quiz.id,
      { title: $('#e-title').value, description: $('#e-desc').value, difficulty: $('#e-diff').value }), 'Details saved.'));
    if ($('#publish')) $('#publish').addEventListener('click', () => act(() => Api.post('/api/teacher/quizzes/' + quiz.id + '/publish'), 'Quiz published. You can now open a session.'));
    if ($('#unpublish')) $('#unpublish').addEventListener('click', () => act(() => Api.post('/api/teacher/quizzes/' + quiz.id + '/unpublish'), 'Quiz is a draft again.'));
    $('#copy').addEventListener('click', async () => {
      try { const c = await Api.post('/api/teacher/quizzes/' + quiz.id + '/copy'); location.hash = '#quiz/' + c.id; }
      catch (err) { showError(msg, err); }
    });
    $('#delete').addEventListener('click', async () => {
      if (!confirm('Delete this quiz with all its sessions and results? This cannot be undone.')) return;
      try { await Api.del('/api/teacher/quizzes/' + quiz.id); location.hash = '#quizzes'; }
      catch (err) { showError(msg, err); }
    });
    $('#quality').addEventListener('click', async () => {
      try {
        const r = await Api.get('/api/teacher/quizzes/' + quiz.id + '/quality');
        const items = r.duplicates.concat(r.warnings);
        $('#quality-box').innerHTML = `<div class="alert ${items.length ? 'info' : 'ok'}"><b>Quality check:</b>
          ${items.length ? '<ul>' + items.map(i => '<li>' + esc(i) + '</li>').join('') + '</ul>' : ' no problems found.'}</div>`;
      } catch (err) { showError(msg, err); }
    });
    if ($('#open-session')) $('#open-session').addEventListener('click', async () => {
      const minutes = prompt('Close the session automatically after how many minutes? Leave empty to keep it open until you close it.', '');
      if (minutes === null) return;
      try {
        const s = await Api.post('/api/teacher/quizzes/' + quiz.id + '/sessions',
          { closesInMinutes: minutes.trim() ? Number(minutes) : null });
        location.hash = '#session/' + s.id;
      } catch (err) { showError(msg, err); }
    });
    if ($('#add-q')) $('#add-q').addEventListener('click', () => questionForm(quiz, null));
    view.querySelectorAll('[data-edit]').forEach(b => b.addEventListener('click', () =>
      questionForm(quiz, quiz.questions.find(q => q.id === Number(b.dataset.edit)))));
    view.querySelectorAll('[data-del]').forEach(b => b.addEventListener('click', () => {
      if (confirm('Delete this question?')) act(() => Api.del('/api/teacher/quizzes/' + quiz.id + '/questions/' + b.dataset.del), 'Question deleted.');
    }));
  }

  function questionForm(quiz, q) {
    const box = $('#q-form-box');
    const opts = q ? q.options : ['', '', '', ''];
    const correct = q ? q.correctOption : 'A';
    box.innerHTML = `
      <div class="card" style="background:#fbfcff;margin-top:14px">
        <h3>${q ? 'Edit question ' + q.number : 'New question'}</h3>
        <label for="qf-text">Question</label>
        <textarea id="qf-text" maxlength="500" style="min-height:70px">${esc(q ? q.text : '')}</textarea>
        <label>Options (select the correct one)</label>
        <div class="options-grid">
          ${LETTERS.map((L, i) => `<div class="opt"><input type="radio" name="qf-correct" value="${L}" ${L === correct ? 'checked' : ''} title="Correct answer">
            <b>${L}</b><input type="text" id="qf-o${i}" maxlength="200" value="${esc(opts[i])}"></div>`).join('')}
        </div>
        <label for="qf-expl">Explanation (shown after submitting)</label>
        <input id="qf-expl" type="text" maxlength="1000" value="${esc(q && q.explanation ? q.explanation : '')}">
        <div id="qf-msg"></div>
        <div class="row" style="margin-top:12px"><button class="primary" id="qf-save">Save question</button>
          <button class="secondary" id="qf-cancel">Cancel</button></div>
      </div>`;
    $('#qf-cancel').addEventListener('click', () => { box.innerHTML = ''; });
    $('#qf-save').addEventListener('click', async () => {
      const body = {
        text: $('#qf-text').value,
        options: [0, 1, 2, 3].map(i => $('#qf-o' + i).value),
        correctOption: document.querySelector('input[name="qf-correct"]:checked').value,
        explanation: $('#qf-expl').value,
      };
      try {
        const updated = q
          ? await Api.put('/api/teacher/quizzes/' + quiz.id + '/questions/' + q.id, body)
          : await Api.post('/api/teacher/quizzes/' + quiz.id + '/questions', body);
        renderEditor(updated);
        showOk($('#editor-msg'), 'Question saved.');
      } catch (err) { showError($('#qf-msg'), err); }
    });
    $('#qf-text').focus();
  }

  // ======================================================= sessions

  async function sessions() {
    loading();
    const v = routeVersion;
    const list = await Api.get('/api/teacher/sessions');
    if (v !== routeVersion) return;
    view.innerHTML = `
      <h1>Sessions</h1>
      <div class="card">
        ${list.length === 0 ? '<p class="empty">No sessions yet. Publish a quiz and click <b>Open session</b>.</p>' : `
        <table><tr><th>Quiz</th><th>Access code</th><th>Status</th><th>Opened</th><th>Closes</th></tr>
          ${list.map(s => `<tr class="clickable" data-href="#session/${s.id}">
            <td>${esc(s.quizTitle)}</td><td><b style="letter-spacing:2px">${esc(s.accessCode)}</b></td>
            <td><span class="badge ${s.open ? 'OPEN' : 'CLOSED'}">${s.open ? 'OPEN' : 'CLOSED'}</span></td>
            <td class="small">${fmtDate(s.createdAt)}</td><td class="small">${s.closesAt ? fmtDate(s.closesAt) : '–'}</td></tr>`).join('')}
        </table>`}
      </div>`;
    bindRowLinks();
  }

  // ======================================================= results

  async function results(id) {
    loading();
    const v = routeVersion;
    const r = await Api.get('/api/teacher/sessions/' + id + '/results');
    if (v !== routeVersion) return;
    const s = r.session, st = r.stats;
    const joinUrl = location.origin + '/?code=' + s.accessCode;
    const maxBucket = Math.max(1, ...st.distribution.map(b => b.count));
    view.innerHTML = `
      <a href="#sessions" class="small">← All sessions</a>
      <div class="row between">
        <div><h1 style="margin:4px 0">${esc(s.quizTitle)}</h1>
          <span class="badge ${s.open ? 'OPEN' : 'CLOSED'}">${s.open ? 'OPEN' : 'CLOSED'}</span>
          <span class="small muted">opened ${fmtDate(s.createdAt)}${s.closesAt ? ' · closes ' + fmtDate(s.closesAt) : ''}</span></div>
        <div class="row">
          <button class="secondary" id="refresh">↻ Refresh</button>
          <button class="secondary" id="csv">⬇ CSV</button>
          ${s.open ? '<button class="danger" id="close">Close session</button>' : ''}
          <button class="danger" id="delete-session">Delete</button>
        </div>
      </div>
      <div id="res-msg"></div>
      <div class="card row between">
        <div><div class="muted small">Students join at <a href="${esc(joinUrl)}" target="_blank">${esc(location.host)}</a> with the code</div>
          <div class="code-box">${esc(s.accessCode)}</div></div>
        <a href="#quiz/${s.quizId}" class="btn secondary">Open quiz</a>
      </div>
      <div class="grid-4">
        ${stat(st.attempts, 'students submitted')}
        ${stat(fmtPct(st.averagePercent), 'average score')}
        ${stat(fmtPct(st.minPercent), 'lowest score')}
        ${stat(fmtPct(st.maxPercent), 'highest score')}
      </div>
      <div class="grid-2" style="margin-top:20px">
        <div class="card"><h3>Score distribution</h3>
          <div class="hist">${st.distribution.map(b => `<div class="col"><b>${b.count}</b>
            <span class="b" style="height:${100 * b.count / maxBucket}%"></span><small>${b.range}</small></div>`).join('')}</div>
        </div>
        <div class="card"><h3>Students</h3>
          ${r.attempts.length === 0 ? '<p class="empty">Nobody has submitted yet.</p>' : `
          <table><tr><th>Name</th><th>ID</th><th>Score</th><th>Submitted</th><th></th></tr>
            ${r.attempts.map(a => `<tr class="clickable" data-attempt="${a.attemptId}"><td>${esc(a.studentName)}</td><td>${esc(a.studentId)}</td>
              <td><b>${a.score}/${a.maxScore}</b> <span class="muted small">${a.percent}%</span></td><td class="small">${fmtDate(a.submittedAt)}</td>
<td><button class="sm danger" data-delete-attempt="${a.attemptId}">Delete</button></td></tr>`).join('')}

          </table>`}
        </div>
      </div>
      <div class="card"><h3>Questions</h3>
        <table><tr><th>#</th><th>Question</th><th>Correct</th><th>Success rate</th><th>A / B / C / D / –</th><th>Most common wrong</th></tr>
          ${st.questions.map(q => `<tr><td>${q.number}</td><td>${esc(q.text)}</td><td><b>${q.correctOption}</b></td>
            <td style="min-width:150px">${q.answered ? rateBar(q.successRate) : '<span class="muted">–</span>'}</td>
            <td class="small" style="white-space:nowrap">${q.chosen.join(' / ')} / ${q.skipped}</td>
            <td>${q.mostCommonWrongOption ? '<b style="color:var(--bad)">' + q.mostCommonWrongOption + '</b>' : '–'}</td></tr>`).join('')}
        </table>
      </div>
      <div id="attempt-box"></div>`;

    const msg = $('#res-msg');
    $('#refresh').addEventListener('click', () => results(id).catch(handleError));
    $('#csv').addEventListener('click', () => Api.download('/api/teacher/sessions/' + id + '/results.csv',
      'results-' + s.accessCode + '.csv').catch(err => showError(msg, err)));
    if ($('#close')) $('#close').addEventListener('click', async () => {
      try { await Api.post('/api/teacher/sessions/' + id + '/close'); results(id).catch(handleError); }
      catch (err) { showError(msg, err); }
    });
    $('#delete-session').addEventListener('click', async () => {
      if (!confirm('Delete this session and all its results?')) return;
      try { await Api.del('/api/teacher/sessions/' + id); location.hash = '#sessions'; }
      catch (err) { showError(msg, err); }
    });
    
    view.querySelectorAll('[data-delete-attempt]').forEach(btn => btn.addEventListener('click', async (e) => {
      e.stopPropagation(); // do not also open the attempt details
      if (!confirm('Delete this attempt? The student will be able to take the quiz again.')) return;
      try {
        await Api.del('/api/teacher/sessions/' + id + '/attempts/' + btn.dataset.deleteAttempt);
        results(id).catch(handleError);
      } catch (err) { showError(msg, err); }
    }));

    view.querySelectorAll('tr[data-attempt]').forEach(tr => tr.addEventListener('click', async () => {
      try {
        const a = await Api.get('/api/teacher/sessions/' + id + '/attempts/' + tr.dataset.attempt);
        $('#attempt-box').innerHTML = `<div class="card"><h3>${esc(a.studentName)} (${esc(a.studentId)}) – ${a.score}/${a.maxScore}</h3>
          <table><tr><th>#</th><th>Question</th><th>Answer</th><th>Correct</th></tr>
          ${a.questions.map(q => `<tr><td>${q.number}</td><td>${esc(q.text)}</td>
            <td>${q.chosenOption ? (q.correct ? '<b style="color:var(--ok)">' : '<b style="color:var(--bad)">') + q.chosenOption + '</b>' : '<span class="muted">–</span>'}</td>
            <td>${q.correctOption}</td></tr>`).join('')}</table></div>`;
        $('#attempt-box').scrollIntoView({ behavior: 'smooth' });
      } catch (err) { showError(msg, err); }
    }));
  }

  init();
})();
