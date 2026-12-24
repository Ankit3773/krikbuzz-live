// Fan chat: history on every (re)connect, live messages, posting with clear errors.
import { api, ApiError, errorText, MATCH_ID } from './api.js';
import { getSession, openLogin, sessionExpired } from './auth.js';
import { el, make, setState } from './dom.js';

const CARD = { id: 'chat', content: 'chat-list' };
const MAX_LENGTH = 280;
const MAX_SHOWN = 100;
let loaded = false;

export function initChat() {
  el('chat-input').addEventListener('input', showCount);
  el('chat-form').addEventListener('submit', send);
  el('chat-retry').addEventListener('click', loadChat);
}

/** Merges the latest 50 into the list. It never clears it, so a message arriving meanwhile can't be lost. */
export async function loadChat() {
  if (!loaded) setState(CARD, 'loading', 'Loading messages…');
  try {
    const { messages } = await api(`/api/matches/${MATCH_ID}/chat?limit=50`);
    loaded = true;
    add(messages);
  } catch {
    if (!loaded) setState(CARD, 'error', "Messages couldn't be loaded.");
  }
}

/** A "chat" socket message. */
export function onChat(message) {
  add([message]);
}

function add(messages) {
  const list = el('chat-list');
  const atEnd = list.hidden || list.scrollHeight - list.scrollTop - list.clientHeight < 40;
  messages.forEach(insert);
  while (list.children.length > MAX_SHOWN) list.firstElementChild.remove();
  if (list.children.length === 0) setState(CARD, 'empty', 'No messages yet. Say hello.');
  else setState(CARD, 'ready');
  if (atEnd) list.scrollTop = list.scrollHeight; // someone reading older messages isn't pulled down
}

/** Keeps the list in id order and skips a message that's already there (our own post also comes by socket). */
function insert(m) {
  const list = el('chat-list');
  let after = list.lastElementChild;
  while (after && Number(after.dataset.id) > m.id) after = after.previousElementSibling;
  if (after && Number(after.dataset.id) === m.id) return;
  const item = make('li');
  item.dataset.id = String(m.id);
  const time = make('time', '', new Date(m.ts).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }));
  time.dateTime = m.ts;
  item.append(make('b', 'chat-name', m.userName), time, make('p', '', m.text));
  if (after) after.after(item); else list.prepend(item);
}

async function send(event) {
  event.preventDefault();
  const input = el('chat-input');
  const text = input.value.trim();
  if (!text) return;
  const session = getSession();
  if (!session) { openLogin('Log in to chat.'); return; }
  const button = el('chat-send');
  if (button.disabled) return;
  button.disabled = true;
  say('');
  try {
    const message = await api(`/api/matches/${MATCH_ID}/chat`, { method: 'POST', token: session.token, body: { text } });
    input.value = '';
    showCount();
    onChat(message);
    el('chat-list').scrollTop = el('chat-list').scrollHeight;
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) sessionExpired();
    else if (e instanceof ApiError && e.status === 429) say(`Slow down. Try again in ${e.problem?.retryAfterSeconds ?? 10} s.`);
    else say(errorText(e)); // 422 "Message blocked by moderation", 400, or no connection: the text stays in the box
  } finally {
    button.disabled = false;
  }
}

function showCount() {
  const used = el('chat-input').value.length;
  el('chat-count').textContent = used === 0 ? '' : `${used}/${MAX_LENGTH}`;
}

function say(text) {
  el('chat-status').textContent = text;
}
