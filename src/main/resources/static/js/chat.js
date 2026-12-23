// Fan chat card: history on load and on every (re)connect, live "chat" messages, posting with clear errors.
import { api, ApiError, errorText } from './api.js';
import { getSession, openLogin } from './auth.js';

const MATCH_ID = 'demo';
const MAX = 280;
const el = (id) => document.getElementById(id);
const seen = new Set();
let initialised = false;

export function initChat() {
  if (initialised) return;
  initialised = true;
  const input = el('chat-input');
  input.addEventListener('input', updateCounter);
  el('chat-form').addEventListener('submit', send);
  updateCounter();
}

/** Replaces the list with the server's latest 50 (chat isn't replayed by the socket, so call this on reconnect). */
export async function loadChat() {
  try {
    const data = await api(`/api/matches/${MATCH_ID}/chat?limit=50`);
    seen.clear();
    el('chat-list').replaceChildren();
    data.messages.forEach(addMessage);
    showEmpty();
    scrollToNewest(true);
  } catch { /* live messages still arrive */ }
}

/** A "chat" socket message. */
export function onChat(message) {
  const stick = nearBottom();
  addMessage(message);
  showEmpty();
  scrollToNewest(stick);
}

async function send(event) {
  event.preventDefault();
  const session = getSession();
  if (!session) { openLogin('Log in to chat.'); return; }
  const input = el('chat-input');
  const text = input.value.trim();
  if (!text) return;
  const button = el('chat-send');
  button.disabled = true;
  status('');
  try {
    const message = await api(`/api/matches/${MATCH_ID}/chat`, { method: 'POST', token: session.token, body: { text } });
    input.value = '';
    updateCounter();
    onChat(message); // the socket echo is ignored by id
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) openLogin('Your session ended. Log in again.');
    else if (e instanceof ApiError && e.status === 429) status(`Slow down. Try again in ${e.problem?.retryAfterSeconds ?? 10} s.`);
    else status(errorText(e));
  } finally {
    button.disabled = false;
  }
}

function addMessage(m) {
  if (seen.has(m.id)) return;
  seen.add(m.id);
  const item = document.createElement('li');
  const name = document.createElement('span');
  name.className = 'chat-name';
  name.textContent = m.userName;
  const text = document.createElement('span');
  text.textContent = ` ${m.text}`;
  item.append(name, text);
  el('chat-list').append(item);
  while (el('chat-list').children.length > 100) el('chat-list').firstElementChild.remove();
}

function nearBottom() {
  const list = el('chat-list');
  return list.scrollHeight - list.scrollTop - list.clientHeight < 40;
}

function scrollToNewest(force) {
  const list = el('chat-list');
  if (force) list.scrollTop = list.scrollHeight;
}

function showEmpty() {
  el('chat-empty').hidden = el('chat-list').children.length > 0;
}

function updateCounter() {
  el('chat-count').textContent = `${el('chat-input').value.length}/${MAX}`;
}

function status(text) {
  el('chat-status').textContent = text;
}
