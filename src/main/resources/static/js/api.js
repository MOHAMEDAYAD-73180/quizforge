// Small helper for calling the QuizForge REST API from the browser.

const Api = (() => {
  const TOKEN_KEY = 'quizforge.token';

  function getToken() {
    try { return localStorage.getItem(TOKEN_KEY); } catch (e) { return null; }
  }

  function setToken(token) {
    try {
      if (token) localStorage.setItem(TOKEN_KEY, token);
      else localStorage.removeItem(TOKEN_KEY);
    } catch (e) { /* storage blocked: the login only lasts for this page */ }
  }

  /** Error thrown for non-2xx responses. Has .status, .message and .details (list of field errors). */
  class ApiError extends Error {
    constructor(status, message, details) {
      super(message);
      this.status = status;
      this.details = details || [];
    }
  }

  async function request(method, path, body) {
    const headers = { 'Accept': 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    const token = getToken();
    if (token) headers['Authorization'] = 'Bearer ' + token;

    let response;
    try {
      response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
      throw new ApiError(0, 'Cannot reach the server. Check your internet connection.');
    }
    if (response.status === 204) return null;
    const text = await response.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (e) { data = null; }
    if (!response.ok) {
      const message = (data && data.message) || ('Request failed (HTTP ' + response.status + ')');
      throw new ApiError(response.status, message, data && data.details);
    }
    return data;
  }

  /** Downloads a protected file (e.g. CSV) using the token, then saves it. */
  async function download(path, filename) {
    const response = await fetch(path, { headers: { 'Authorization': 'Bearer ' + getToken() } });
    if (!response.ok) throw new ApiError(response.status, 'Download failed (HTTP ' + response.status + ')');
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }

  return {
    getToken, setToken, ApiError, download,
    get: (p) => request('GET', p),
    post: (p, b) => request('POST', p, b === undefined ? {} : b),
    put: (p, b) => request('PUT', p, b),
    del: (p) => request('DELETE', p),
  };
})();

// ---------- UI helpers used by every page ----------

/** Escapes text before putting it into innerHTML (prevents XSS from quiz text or student names). */
function esc(value) {
  if (value === null || value === undefined) return '';
  return String(value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function $(selector, root) { return (root || document).querySelector(selector); }

/** Shows an error (with field details) inside the given element. */
function showError(el, err) {
  const details = (err && err.details && err.details.length)
    ? '<ul>' + err.details.map(d => '<li>' + esc(d) + '</li>').join('') + '</ul>' : '';
  el.innerHTML = '<div class="alert error">' + esc(err && err.message ? err.message : String(err)) + details + '</div>';
}

function showOk(el, message) {
  el.innerHTML = '<div class="alert ok">' + esc(message) + '</div>';
}

function fmtDate(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

function fmtPct(v) {
  return (v === null || v === undefined) ? '–' : v + '%';
}

const LETTERS = ['A', 'B', 'C', 'D'];
