// Predict card. The server decides what's allowed (innings, lock, duplicates); this file works out which
// over is next, sends the pick, and shows how earlier picks did.
import { api, ApiError, errorText, MATCH_ID } from './api.js';
import { getSession, onSessionChange, openLogin, sessionExpired } from './auth.js';
import { inningsEnded, overEnded, overKey } from './cricket.js';
import { el, make } from './dom.js';

const LAST_OVER = 19; // overs are 0-based on the API: 0..19
const RANGES = ['0-5', '6-10', '11+'];

let target = null; // { cycle, innings, over }: the next over nobody has bowled yet
let sending = false;
let owner = null; // whose picks these are
let over = { key: '', runs: 0 };
const picks = new Map(); // "cycle:innings:over" → { bucket, points }

const buttons = () => [...document.querySelectorAll('[data-bucket]')];
const label = (bucket) => bucket.replace('-', '–');

export function initPredict() {
  owner = getSession()?.user.id ?? null;
  buttons().forEach((button) => button.addEventListener('click', () => predict(button.dataset.bucket)));
  onSessionChange((session) => {
    const next = session?.user.id ?? null;
    if (next !== owner) { // another fan on this device must not see the last one's picks
      owner = next;
      picks.clear();
      say('');
    }
    render();
  });
}

/** Called for every ball, from history, replay or live, in seq order. */
export function predictOnBall(ball) {
  const key = overKey(ball);
  if (over.key !== key) over = { key, runs: 0 };
  over.runs += ball.runs + ball.extras;
  const pick = picks.get(key);
  if (pick && overEnded(ball)) pick.points = points(pick.bucket, over.runs);
  target = nextOver(ball);
  render();
}

async function predict(bucket) {
  if (!target || sending || currentPick()) return;
  const session = getSession();
  if (!session) { openLogin('Log in to predict.'); return; }
  const t = target;
  sending = true;
  say('Sending your pick…');
  render();
  try {
    await api(`/api/matches/${MATCH_ID}/predictions`, {
      method: 'POST', token: session.token, body: { innings: t.innings, over: t.over, bucket },
    });
    picks.set(overKey(t), { bucket, points: null });
    say(`Your pick: ${label(bucket)} runs for over ${t.over + 1}.`);
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) { say(''); sessionExpired(); } else say(errorText(e));
  } finally {
    sending = false;
    render();
  }
}

const currentPick = () => target && picks.get(overKey(target));

function render() {
  const pick = currentPick();
  const closed = !target || sending || Boolean(pick);
  el('predict-target').textContent = target
    ? `Over ${target.over + 1}, innings ${target.innings}${getSession() ? '' : '. Log in to play.'}`
    : 'Last over of the innings. Picks open again for the next one.';
  buttons().forEach((button) => {
    button.setAttribute('aria-pressed', String(pick?.bucket === button.dataset.bucket));
    button.setAttribute('aria-disabled', String(closed)); // not "disabled": that would throw keyboard focus away
  });
  el('picks').replaceChildren(...[...picks].reverse().slice(0, 5).map(([key, p]) => {
    const [, innings, number] = key.split(':').map(Number);
    const item = make('li', '', `Over ${number + 1}, innings ${innings}: ${label(p.bucket)}`);
    item.append(make('b', p.points ? 'won' : '', p.points == null ? 'waiting' : `+${p.points}`));
    return item;
  }));
}

function nextOver(ball) {
  if (inningsEnded(ball.score)) {
    return ball.innings === 1
      ? { cycle: ball.cycle, innings: 2, over: 0 }
      : { cycle: ball.cycle + 1, innings: 1, over: 0 };
  }
  return ball.over === LAST_OVER ? null : { cycle: ball.cycle, innings: ball.innings, over: ball.over + 1 };
}

/** Shown straight away on the card; the points that count are the server's, on the leaderboard. */
function points(bucket, runs) {
  const actual = runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
  return [10, 3, 0][Math.abs(RANGES.indexOf(bucket) - actual)];
}

function say(text) {
  el('predict-msg').textContent = text;
}
