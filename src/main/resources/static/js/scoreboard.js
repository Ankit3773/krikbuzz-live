// The board at the top: score, overs, run rate, the chase, this over's balls, and one spoken line per ball.
import { el, make, setState } from './dom.js';
import { inningsEnded, outcome, overKey, situation } from './cricket.js';

const CARD = { id: 'score', content: 'score-body' };
let overBalls = [];
let announceTimer = 0;

export function scoreLoading() {
  setState(CARD, 'loading', 'Loading the match…');
}

export function scoreError(text) {
  setState(CARD, 'error', text);
}

export function scoreEmpty() {
  setState(CARD, 'empty', 'The match is about to start.');
}

export function showBall(ball, teams) {
  const s = ball.score;
  setState(CARD, 'ready');
  el('batting').textContent = ball.innings === 1 ? teams.a : teams.b;
  el('innings').textContent = `Innings ${ball.innings} of 2`;
  el('score').textContent = `${s.runs}/${s.wickets}`;
  el('overs').textContent = s.overs;
  el('rate').textContent = s.runRate.toFixed(2);
  const line = situation(ball, teams);
  el('chase').textContent = line;
  el('chase').hidden = line === '';
  el('latest').textContent = `${ball.bowler} to ${ball.batter}: ${outcome(ball).words.toLowerCase()}`;

  if (overBalls.length > 0 && overKey(overBalls[0]) !== overKey(ball)) overBalls = [];
  overBalls.push(ball);
  el('this-over').replaceChildren(...overBalls.map(chipItem));
  announce(ball, teams);
}

function chipItem(ball) {
  const item = make('li');
  item.append(...chip(ball));
  return item;
}

/** A coloured chip, plus the same thing in words for screen readers (so colour is never the only signal). */
export function chip(ball) {
  const o = outcome(ball);
  const visible = make('span', `chip ${o.cls}`, o.short);
  visible.setAttribute('aria-hidden', 'true');
  return [visible, make('span', 'visually-hidden', o.words)];
}

/** Waits a moment, so a replay of many balls is announced once, with the latest score. */
function announce(ball, teams) {
  clearTimeout(announceTimer);
  announceTimer = setTimeout(() => {
    const s = ball.score;
    const end = inningsEnded(s) ? ` ${situation(ball, teams)}` : '';
    el('announce').textContent = `${outcome(ball).words}. ${s.runs} for ${s.wickets}, ${s.overs} overs.${end}`;
  }, 200);
}
