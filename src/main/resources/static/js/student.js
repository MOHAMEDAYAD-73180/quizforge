// Student page: load the quiz by access code, collect answers, submit, show the result.

(() => {
  const params = new URLSearchParams(location.search);
  const code = (params.get('code') || '').toUpperCase();
  const studentName = params.get('name') || '';
  const studentId = params.get('sid') || '';
  let quiz = null;

  if (!code || !studentName || !studentId) {
    location.href = '/?code=' + encodeURIComponent(code);
    return;
  }
  $('#who').textContent = studentName + ' (' + studentId + ')';

  async function load() {
    try {
      quiz = await Api.get('/api/public/sessions/' + encodeURIComponent(code));
      render();
    } catch (err) {
      $('#loading').classList.add('hidden');
      if (err.status === 410) err.message = 'This session is closed. Ask your teacher for a new code.';
      if (err.status === 404) err.message = 'No quiz with this code.';
      showError($('#msg'), err);
    }
  }

  function render() {
    $('#loading').classList.add('hidden');
    $('#take').classList.remove('hidden');
    $('#title').textContent = quiz.title;
    $('#description').textContent = quiz.description || '';
    const diff = $('#difficulty');
    diff.textContent = quiz.difficulty;
    diff.classList.add(quiz.difficulty);
    $('#code-label').textContent = quiz.accessCode;
    if (quiz.closesAt) $('#closes').textContent = 'Closes at ' + fmtDate(quiz.closesAt);

    $('#quiz-form').innerHTML = quiz.questions.map(q => `
      <div class="question" data-q="${q.id}">
        <div class="num">Question ${q.number} of ${quiz.questions.length}</div>
        <div class="text">${esc(q.text)}</div>
        ${q.options.map((o, i) => `
          <label class="option">
            <input type="radio" name="q${q.id}" value="${LETTERS[i]}">
            <span class="letter">${LETTERS[i]}</span><span>${esc(o)}</span>
          </label>`).join('')}
      </div>`).join('');

    $('#quiz-form').addEventListener('change', (e) => {
      if (e.target.type !== 'radio') return;
      const box = e.target.closest('.question');
      box.querySelectorAll('.option').forEach(l => l.classList.remove('selected'));
      e.target.closest('.option').classList.add('selected');
      updateProgress();
    });
    updateProgress();
  }

  function answers() {
    return quiz.questions.map(q => {
      const checked = document.querySelector(`input[name="q${q.id}"]:checked`);
      return { questionId: q.id, option: checked ? checked.value : null };
    });
  }

  function updateProgress() {
    const done = answers().filter(a => a.option).length;
    const total = quiz.questions.length;
    $('#progress-text').textContent = done + ' of ' + total + ' answered';
    $('#progress-bar').style.width = (100 * done / total) + '%';
  }

  $('#submit-btn').addEventListener('click', async () => {
    const list = answers();
    const missing = list.filter(a => !a.option).length;
    if (missing > 0 && !confirm(missing + ' question(s) are not answered. Submit anyway?')) return;
    $('#submit-btn').disabled = true;
    try {
      const result = await Api.post('/api/public/sessions/' + encodeURIComponent(code) + '/attempts',
        { studentName, studentId, answers: list });
      showResult(result);
    } catch (err) {
      showError($('#submit-msg'), err);
      $('#submit-btn').disabled = false;
    }
  });

  function showResult(r) {
    $('#take').classList.add('hidden');
    $('#result').classList.remove('hidden');
    window.scrollTo(0, 0);
    $('#score').textContent = r.percent + '%';
    $('#score-text').textContent = r.score + ' of ' + r.maxScore + ' correct · ' + r.studentName + ' (' + r.studentId + ')';
    $('#review').innerHTML = r.questions.map(q => `
      <div class="question">
        <div class="num">Question ${q.number} · ${q.correct ? '<span style="color:var(--ok)">correct</span>'
          : (q.chosenOption ? '<span style="color:var(--bad)">wrong</span>' : '<span class="muted">not answered</span>')}</div>
        <div class="text">${esc(q.text)}</div>
        ${q.options.map((o, i) => {
          const letter = LETTERS[i];
          const cls = letter === q.correctOption ? 'correct' : (letter === q.chosenOption ? 'wrong' : '');
          const mark = letter === q.correctOption ? ' ✓' : (letter === q.chosenOption ? ' ✗ your answer' : '');
          return `<div class="option ${cls}"><span class="letter">${letter}</span><span>${esc(o)}<b>${mark}</b></span></div>`;
        }).join('')}
        ${q.explanation ? `<div class="explanation">${esc(q.explanation)}</div>` : ''}
      </div>`).join('');
  }

  load();
})();
