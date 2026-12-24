// "Ask the match": one question at a time, answered from the match's own data (or refused).
import { api, ApiError, errorText, MATCH_ID } from './api.js';
import { getSession } from './auth.js';
import { el } from './dom.js';

let onAnswer = () => {};

/** onAnswer(text) is called with each real answer (the voice feature reads it aloud). */
export function initAsk(options = {}) {
  onAnswer = options.onAnswer ?? onAnswer;
  el('ask-form').addEventListener('submit', (event) => { event.preventDefault(); ask(); });
  el('ask-retry').addEventListener('click', ask);
  document.querySelectorAll('[data-ask]').forEach((button) =>
    button.addEventListener('click', () => askThis(button.dataset.ask)));
}

export function askThis(question) {
  el('ask-input').value = question;
  return ask();
}

async function ask() {
  const question = el('ask-input').value.trim();
  const button = el('ask-send');
  if (!question || button.disabled) return;
  button.disabled = true;
  el('ask-retry').hidden = true;
  show('Checking the match data…');
  try {
    const { answer } = await api(`/api/matches/${MATCH_ID}/ask`, {
      method: 'POST', token: getSession()?.token, body: { question },
    });
    show(answer);
    onAnswer(answer);
  } catch (e) {
    if (e instanceof ApiError && e.status === 429) {
      show(`Too many questions. Try again in ${e.problem?.retryAfterSeconds ?? 60} s.`);
    } else {
      show(errorText(e));
      el('ask-retry').hidden = false;
    }
  } finally {
    button.disabled = false;
  }
}

export function show(text) {
  el('ask-answer').textContent = text;
}
