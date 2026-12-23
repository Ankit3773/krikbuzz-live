// Login/signup dialog and the session (token + user). The token lives in localStorage so a reload keeps you
// logged in; everything on the page is written with textContent, so injected script can't run to read it.
import { api, errorText } from './api.js';

const KEY = 'krikbuzz.session';
const el = (id) => document.getElementById(id);
const listeners = [];
let session = load();
let mode = 'login';

export function getSession() {
  if (session && isExpired(session.token)) setSession(null);
  return session;
}

export function onSessionChange(listener) {
  listeners.push(listener);
}

export function logout() {
  setSession(null);
}

export function openLogin(message = '') {
  setMode('login');
  el('auth-error').textContent = message;
  el('auth-dialog').showModal();
  el('auth-email').focus();
}

export function initAuth() {
  el('login-btn').addEventListener('click', () => openLogin());
  el('logout-btn').addEventListener('click', logout);
  el('auth-cancel').addEventListener('click', () => el('auth-dialog').close());
  el('auth-switch').addEventListener('click', () => setMode(mode === 'login' ? 'signup' : 'login'));
  el('auth-form').addEventListener('submit', submit);
  renderHeader();
}

async function submit(event) {
  event.preventDefault();
  const email = el('auth-email').value.trim();
  const password = el('auth-password').value;
  const name = el('auth-name').value.trim();
  const button = el('auth-submit');
  button.disabled = true;
  el('auth-error').textContent = '';
  try {
    const body = mode === 'signup' ? { email, password, name } : { email, password };
    const result = await api(`/api/auth/${mode}`, { method: 'POST', body });
    setSession({ token: result.token, user: result.user });
    el('auth-password').value = '';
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
  el('auth-name').required = signup;
  el('auth-password').autocomplete = signup ? 'new-password' : 'current-password';
  el('auth-error').textContent = '';
}

function setSession(next) {
  session = next;
  try {
    if (next) localStorage.setItem(KEY, JSON.stringify(next));
    else localStorage.removeItem(KEY);
  } catch { /* storage blocked: session lasts until reload */ }
  renderHeader();
  listeners.forEach((listener) => listener(session));
}

function renderHeader() {
  const s = session;
  el('who-name').textContent = s ? s.user.name : '';
  el('login-btn').hidden = Boolean(s);
  el('logout-btn').hidden = !s;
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
