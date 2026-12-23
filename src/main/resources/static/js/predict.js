// Predict card and leaderboard. The server decides what's allowed (innings, lock, duplicates);
// this file only works out which over is next so the card can show it.
import { api, ApiError, errorText } from './api.js';
import { getSession, onSessionChange, openLogin } from './auth.js';

const MATCH_ID = 'demo';
const LAST_OVER = 19; // overs are 0-based on the API: 0..19
const BUCKETS = ['0-5', '6-10', '11+'];
const el = (id) => document.getElementById(id);

let startCycle = 1;
let target = { cycle: 1, innings: 1, over: 0 }; // the next over nobody has bowled yet, or null
const picks = new Map(); // "cycle:innings:over" → { bucket, points }
const overRuns = new Map(); // "cycle:innings:over" → runs seen so far
let lastBoard = [];

const key = (c, i, o) => `${c}:${i}:${o}`;

let initialised = false;

/** Safe to call again when the page retries its first load: buttons are wired once. */
export function initPredict(cycle) {
  if (initialised) return;
  initialised = true;
  startCycle = cycle ?? 1;
  target = { cycle: startCycle, innings: 1, over: 0 };
  document.querySelectorAll('[data-bucket]').forEach((button) =>
    button.addEventListener('click', () => predict(button.dataset.bucket)));
  onSessionChange(() => { renderCard(); showLeaderboard(lastBoard); });
  renderCard();
}

/** Called for every ball, from history, replay or live, in seq order. */
export function predictOnBall(ball) {
  const k = key(ball.cycle, ball.innings, ball.over);
  overRuns.set(k, (overRuns.get(k) ?? 0) + ball.runs + ball.extras);

  const inningsOver = inningsEnded(ball.score);
  const overDone = (ball.legal && ball.score.overs.endsWith('.0')) || inningsOver;
  if (overDone && picks.has(k)) {
    const pick = picks.get(k);
    pick.points = points(pick.bucket, overRuns.get(k));
  }
  target = nextTarget(ball, inningsOver);
  renderCard();
}

export async function loadLeaderboard() {
  try {
    const data = await api(`/api/matches/${MATCH_ID}/leaderboard`);
    showLeaderboard(data.leaderboard);
  } catch { /* the next live push fills it */ }
}

export function showLeaderboard(entries) {
  lastBoard = entries ?? [];
  const myId = getSession()?.user.id;
  const body = el('lb-body');
  body.replaceChildren(...lastBoard.map((entry) => {
    const row = document.createElement('tr');
    if (entry.userId === myId) row.className = 'me';
    for (const [text, cls] of [[entry.rank, ''], [entry.name, ''], [entry.points, 'num']]) {
      const cell = document.createElement('td');
      cell.textContent = String(text);
      if (cls) cell.className = cls;
      row.append(cell);
    }
    return row;
  }));
  el('lb').hidden = lastBoard.length === 0;
  el('lb-empty').hidden = lastBoard.length > 0;
}

async function predict(bucket) {
  const session = getSession();
  if (!session) { openLogin('Log in to predict.'); return; }
  if (!target) return;
  const t = target;
  setButtonsDisabled(true);
  try {
    await api(`/api/matches/${MATCH_ID}/predictions`, {
      method: 'POST', token: session.token, body: { innings: t.innings, over: t.over, bucket },
    });
    picks.set(key(t.cycle, t.innings, t.over), { bucket, points: null });
    message(`Locked in ${label(bucket)} for over ${t.over + 1}.`);
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) openLogin('Your session ended. Log in again.');
    else message(errorText(e));
  } finally {
    setButtonsDisabled(false);
    renderCard();
  }
}

function renderCard() {
  const logged = Boolean(getSession());
  const pick = target && picks.get(key(target.cycle, target.innings, target.over));
  el('predict-target').textContent = target
    ? `Innings ${target.innings} · Over ${target.over + 1}${logged ? '' : ' · log in to predict'}`
    : 'Last over in progress. Predictions open again next innings.';
  document.querySelectorAll('[data-bucket]').forEach((button) => {
    button.setAttribute('aria-pressed', String(pick?.bucket === button.dataset.bucket));
    button.disabled = !target || Boolean(pick);
  });
  renderPicks();
}

function renderPicks() {
  const items = [...picks.entries()].reverse().slice(0, 10).map(([k, pick]) => {
    const [, innings, over] = k.split(':').map(Number);
    const item = document.createElement('li');
    const result = pick.points == null ? 'open' : `+${pick.points}`;
    item.textContent = `Inn ${innings}, over ${over + 1}: ${label(pick.bucket)} · ${result}`;
    return item;
  });
  el('picks').replaceChildren(...items);
}

function nextTarget(ball, inningsOver) {
  if (inningsOver) {
    return ball.innings === 1
      ? { cycle: ball.cycle, innings: 2, over: 0 }
      : { cycle: ball.cycle + 1, innings: 1, over: 0 };
  }
  const over = ball.over + 1;
  return over > LAST_OVER ? null : { cycle: ball.cycle, innings: ball.innings, over };
}

/** Same end-of-innings rule as the server: 10 wickets, 20 overs, or target reached. */
function inningsEnded(score) {
  return score.wickets >= 10 || score.overs === '20.0' || (score.target != null && score.runs >= score.target);
}

function points(bucket, runs) {
  const actual = runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
  const distance = Math.abs(BUCKETS.indexOf(bucket) - actual);
  return distance === 0 ? 10 : distance === 1 ? 3 : 0;
}

const label = (bucket) => bucket.replace('-', '–');

function setButtonsDisabled(disabled) {
  document.querySelectorAll('[data-bucket]').forEach((button) => { button.disabled = disabled; });
}

function message(text) {
  el('predict-msg').textContent = text;
}
