// Live page: score, feed, predictions, leaderboard. All text goes in with textContent, never innerHTML.
import { initAsk } from './ask.js';
import { initAuth } from './auth.js';
import { initChat, loadChat, onChat } from './chat.js';
import { initPredict, loadLeaderboard, predictOnBall, showLeaderboard } from './predict.js';

const MATCH_ID = 'demo';
const FEED_SIZE = 60;

let lastSeq = 0;
let teams = { a: 'Team A', b: 'Team B' };

const el = (id) => document.getElementById(id);

async function start() {
  try {
    const matches = await getJson('/api/matches');
    const match = matches.matches.find((m) => m.id === MATCH_ID);
    if (!match) throw new Error('demo match missing');
    teams = { a: match.teamA, b: match.teamB };
    el('title').textContent = match.title;
    initPredict(match.cycle);
    initChat();
    initAsk();

    const since = Math.max(0, match.lastSeq - FEED_SIZE);
    const history = await getJson(`/api/matches/${MATCH_ID}/balls?since=${since}`);
    history.balls.forEach(onBall);
    if (history.balls.length === 0) el('feed-empty').hidden = false;
    setStatus('');
  } catch (e) {
    setStatus('Could not load the match. Retrying…');
    setTimeout(start, 3000);
    return;
  }
  connect();
}

function connect() {
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  const socket = new WebSocket(`${scheme}://${location.host}/ws?matchId=${MATCH_ID}&since=${lastSeq}`);
  socket.onopen = () => {
    setStatus('');
    loadLeaderboard(); // pushes aren't replayed, so fetch the leaderboard and chat fresh after every (re)connect
    loadChat();
  };
  socket.onmessage = (event) => {
    const message = JSON.parse(event.data);
    if (message.type === 'ball') onBall(message);
    else if (message.type === 'leaderboard') showLeaderboard(message.leaderboard);
    else if (message.type === 'chat') onChat(message);
    else if (message.type === 'commentary') onCommentary(message);
  };
  socket.onclose = () => {
    setStatus('Reconnecting…');
    setTimeout(connect, 2000); // proper backoff comes on Day 5
  };
}

function onBall(ball) {
  if (ball.seq <= lastSeq) return; // already shown
  lastSeq = ball.seq;
  el('feed-empty').hidden = true;
  showScore(ball);
  addToFeed(ball);
  predictOnBall(ball);
}

function showScore(ball) {
  const s = ball.score;
  const battingTeam = ball.innings === 1 ? teams.a : teams.b;
  el('batting').textContent = `${battingTeam} · Innings ${ball.innings} · Match ${ball.cycle}`;
  el('score').textContent = `${s.runs}/${s.wickets} (${s.overs})`;
  const parts = [`Run rate ${s.runRate.toFixed(2)}`];
  if (s.target != null) parts.push(`Target ${s.target} · need ${Math.max(0, s.target - s.runs)}`);
  el('meta').textContent = parts.join(' · ');
}

function addToFeed(ball) {
  const item = document.createElement('li');
  const head = document.createElement('div');
  head.className = 'ball-head';

  const over = document.createElement('span');
  over.className = 'over';
  over.textContent = `${ball.over}.${ball.ballInOver}`;

  const outcome = document.createElement('span');
  const label = outcomeLabel(ball);
  outcome.className = `outcome ${label.cls}`;
  outcome.textContent = label.text;

  const who = document.createElement('span');
  who.textContent = `${ball.bowler} to ${ball.batter}`;

  head.append(over, outcome, who);
  const commentary = document.createElement('p');
  commentary.className = 'commentary';
  commentary.textContent = ball.commentary ?? '';

  item.dataset.seq = String(ball.seq);
  item.append(head, commentary);
  if (ball.commentarySource === 'AI') item.append(aiBadge());
  const feed = el('feed');
  feed.prepend(item);
  while (feed.children.length > FEED_SIZE) feed.lastElementChild.remove();
}

/** An AI line that arrived after its ball: replace the template text in place. */
function onCommentary(message) {
  const item = el('feed').querySelector(`li[data-seq="${message.seq}"]`);
  if (!item) return; // already scrolled out of the feed
  item.querySelector('.commentary').textContent = message.text;
  if (message.source === 'AI' && !item.querySelector('.ai-badge')) item.append(aiBadge());
}

function aiBadge() {
  const badge = document.createElement('span');
  badge.className = 'ai-badge';
  badge.textContent = 'AI';
  badge.title = 'Commentary written by AI from this ball\'s data';
  return badge;
}

function outcomeLabel(ball) {
  if (ball.wicket) return { text: 'W', cls: 'out' };
  if (ball.extraType === 'WIDE') return { text: 'wd', cls: '' };
  if (ball.extraType === 'NO_BALL') return { text: 'nb', cls: '' };
  if (ball.runs === 4) return { text: '4', cls: 'four' };
  if (ball.runs === 6) return { text: '6', cls: 'six' };
  return { text: ball.runs === 0 ? '•' : String(ball.runs), cls: '' };
}

function setStatus(text) {
  el('status').textContent = text;
}

async function getJson(path) {
  const response = await fetch(path, { headers: { Accept: 'application/json' } });
  if (!response.ok) throw new Error(`${path} → ${response.status}`);
  return response.json();
}

initAuth();
start();
