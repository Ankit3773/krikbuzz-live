// Ball-by-ball list, newest first, with a summary row after each over. AI lines can replace a template later.
import { el, make, setState } from './dom.js';
import { inningsKey, overEnded, overKey, plural } from './cricket.js';
import { chip } from './scoreboard.js';

const CARD = { id: 'feed', content: 'feed-scroll' };
const MAX_ROWS = 70;

let over = null; // { key, runs, complete }: complete = we saw this over from its first ball
let lastInnings = null;

export function feedLoading() {
  if (el('feed').children.length === 0) setState(CARD, 'loading', 'Loading the latest balls…');
}

export function feedError() {
  if (el('feed').children.length === 0) setState(CARD, 'error', "The balls couldn't be loaded. Use Retry at the top.");
}

export function feedEmpty() {
  setState(CARD, 'empty', 'No balls yet. The first one is on its way.');
}

export function addBall(ball, teams) {
  setState(CARD, 'ready');
  const list = el('feed');
  if (lastInnings !== inningsKey(ball)) {
    if (lastInnings !== null) {
      list.prepend(make('li', 'mark', `${ball.innings === 1 ? `New match. ${teams.a}` : teams.b} batting`));
    }
    lastInnings = inningsKey(ball);
  }
  if (over?.key !== overKey(ball)) over = { key: overKey(ball), runs: 0, complete: over !== null };
  over.runs += ball.runs + ball.extras;

  list.prepend(row(ball));
  if (overEnded(ball) && over.complete) {
    list.prepend(make('li', 'mark', `Over ${ball.over + 1}: ${plural(over.runs, 'run')} · ${ball.score.runs}/${ball.score.wickets}`));
  }
  while (list.children.length > MAX_ROWS) list.lastElementChild.remove();
}

/** An AI line that arrived after its ball: replace the template text in place. */
export function updateCommentary(message) {
  const item = el('feed').querySelector(`li[data-seq="${Number(message.seq)}"]`);
  if (!item) return; // already gone from the list
  item.querySelector('.commentary').textContent = message.text;
  if (message.source === 'AI' && !item.querySelector('.ai-badge')) item.querySelector('.ball-head').append(aiBadge());
}

function row(ball) {
  const item = make('li', 'ball');
  item.dataset.seq = String(ball.seq);
  const head = make('div', 'ball-head');
  head.append(make('span', 'over', `${ball.over}.${ball.ballInOver}`), ...chip(ball), make('span', 'players', `${ball.bowler} to ${ball.batter}`));
  if (ball.commentarySource === 'AI') head.append(aiBadge());
  item.append(head, make('p', 'commentary', ball.commentary ?? ''));
  return item;
}

function aiBadge() {
  const badge = make('span', 'ai-badge', 'AI');
  badge.title = "Written by AI from this ball's data";
  return badge;
}
