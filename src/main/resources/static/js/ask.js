// "Ask the match": one question at a time, answered from the match's own data (or refused).
import { api, ApiError, errorText } from './api.js';
import { getSession } from './auth.js';

const MATCH_ID = 'demo';
const el = (id) => document.getElementById(id);
let initialised = false;

export function initAsk() {
  if (initialised) return;
  initialised = true;
  el('ask-form').addEventListener('submit', ask);
}

async function ask(event) {
  event.preventDefault();
  const question = el('ask-input').value.trim();
  if (!question) return;
  const button = el('ask-send');
  button.disabled = true;
  el('ask-answer').textContent = 'Checking the match data…';
  try {
    const { answer } = await api(`/api/matches/${MATCH_ID}/ask`, {
      method: 'POST', token: getSession()?.token, body: { question },
    });
    el('ask-answer').textContent = answer;
  } catch (e) {
    el('ask-answer').textContent = e instanceof ApiError && e.status === 429
      ? `Too many questions. Try again in ${e.problem?.retryAfterSeconds ?? 60} s.`
      : errorText(e);
  } finally {
    button.disabled = false;
  }
}
