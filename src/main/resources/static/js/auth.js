// Login/signup dialog and the session (token + user). The token lives in localStorage so a reload keeps you
// logged in; page text is only ever written with textContent, so chat or names can't inject a script to read it.
import { api, errorText } from './api.js';
import { el } from './dom.js';

const KEY = 'krikbuzz.session';
const listeners = [];
let session = load();
let mode = 'login';

export function getSession() {
  if (session && isExpired(session.token)) setSession(null);
  return session;
}

/** Called with the new session (or null) after every login, signup, logout or expiry. */
export function onSessionChange(listener) {
  listeners.push(listener);
}

/** The server said 401: the token is no good any more, so log out here too and ask again. */
export function sessionExpired() {
  setSession(null);
  openLogin('Your session ended. Log in again.');
}

export function openLogin(message = '') {
  setMode('login');
  el('auth-error').textContent = message;
  if (!el('auth-dialog').open) el('auth-dialog').showModal(); // focus returns to the opener on close, Esc closes
  el('auth-email').focus();
}

export function initAuth() {
  el('login-btn').addEventListener('click', () => openLogin());
  el('logout-btn').addEventListener('click', () => { setSession(null); el('login-btn').focus(); });
  el('auth-cancel').addEventListener('click', () => el('auth-dialog').close());
  el('auth-dialog').addEventListener('close', () => { el('auth-password').value = ''; });
  el('auth-switch').addEventListener('click', () => {
    setMode(mode === 'login' ? 'signup' : 'login');
    el(mode === 'signup' ? 'auth-name' : 'auth-email').focus();
  });
  el('auth-form').addEventListener('submit', submit);
  renderHeader();
}

async function submit(event) {
  event.preventDefault();
  const button = el('auth-submit');
  if (button.disabled) return;
  const email = el('auth-email').value.trim();
  const password = el('auth-password').value;
  const name = el('auth-name').value.trim();
  button.disabled = true;
  el('auth-error').textContent = '';
  try {
    const body = mode === 'signup' ? { email, password, name } : { email, password };
    const result = await api(`/api/auth/${mode}`, { method: 'POST', body });
    setSession({ token: result.token, user: result.user });
    el('auth-dialog').close();
  } catch (e) {
    el('auth-error').textContent = errorText(e);
  } finally {
    button.disabled = false;
  }
}

function setMode(next) {
  mode = next;
  const signup = mode === 'signup';
  el('auth-heading').textContent = signup ? 'Sign up' : 'Log in';
  el('auth-submit').textContent = signup ? 'Create account' : 'Log in';
  el('auth-switch').textContent = signup ? 'Have an account? Log in' : 'New here? Sign up';
  el('name-row').hidden = !signup;
  el('pw-hint').hidden = !signup;
  el('auth-name').required = signup;
  el('auth-password').autocomplete = signup ? 'new-password' : 'current-password';
  el('auth-error').textContent = '';
}

function setSession(next) {
  session = next;
  try {
    if (next) localStorage.setItem(KEY, JSON.stringify(next));
    else localStorage.removeItem(KEY);
  } catch { /* storage blocked: the session lasts until reload */ }
  renderHeader();
  listeners.forEach((listener) => listener(session));
}

function renderHeader() {
  el('who-name').textContent = session ? session.user.name : '';
  el('login-btn').hidden = Boolean(session);
  el('logout-btn').hidden = !session;
}

function load() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY));
    return saved?.token && !isExpired(saved.token) ? saved : null;
  } catch {
    return null;
  }
}

/** Reads exp from the JWT payload; the server still checks the signature on every request. */
function isExpired(token) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}
