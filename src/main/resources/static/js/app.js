// Starts the page: loads the match and its latest balls, then keeps everything live through one socket.
import { api, MATCH_ID } from './api.js';
import { initAsk } from './ask.js';
import { initAuth } from './auth.js';
import { initChat, loadChat, onChat } from './chat.js';
import { el } from './dom.js';
import { addBall, feedEmpty, feedError, feedLoading, updateCommentary } from './feed.js';
import { initLeaderboard, loadLeaderboard, showLeaderboard } from './leaderboard.js';
import { initPredict, predictOnBall } from './predict.js';
import { scoreEmpty, scoreError, scoreLoading, showBall } from './scoreboard.js';
import { startSocket } from './socket.js';
import { initVoice, readAloud } from './voice.js';

const HISTORY = 60; // balls loaded on opening the page
const AUTO_RETRY_MS = 8000;

let teams = { a: 'Team A', b: 'Team B' };
let starting = false;
let started = false;
let retryTimer = 0;

initAuth();
initPredict();
initLeaderboard();
initChat();
initAsk({ onAnswer: readAloud });
initVoice();
el('score-retry').addEventListener('click', start);
window.addEventListener('online', start);
start();

async function start() {
  if (starting || started) return;
  starting = true;
  clearTimeout(retryTimer);
  scoreLoading();
  feedLoading();
  try {
    const { matches } = await api('/api/matches');
    const match = matches.find((m) => m.id === MATCH_ID);
    teams = { a: match.teamA, b: match.teamB };
    const { balls } = await api(`/api/matches/${MATCH_ID}/balls?since=${Math.max(0, match.lastSeq - HISTORY)}`);
    if (balls.length === 0) { scoreEmpty(); feedEmpty(); }
    balls.forEach(onBall);
    started = true;
    startSocket({
      lastSeq: balls.at(-1)?.seq ?? 0,
      onBall,
      onState,
      handlers: {
        commentary: updateCommentary,
        leaderboard: (message) => showLeaderboard(message.leaderboard),
        chat: onChat,
      },
    });
  } catch {
    scoreError("The match couldn't be loaded. Trying again shortly.");
    feedError();
    retryTimer = setTimeout(start, AUTO_RETRY_MS);
  } finally {
    starting = false;
  }
}

function onBall(ball) {
  showBall(ball, teams);
  addBall(ball, teams);
  predictOnBall(ball);
}

function onState(state) {
  const live = state === 'live';
  el('banner').hidden = live;
  el('banner').textContent = live ? '' : 'Connection lost. Reconnecting… You won\'t miss any balls.';
  if (live) {
    // The socket replays missed balls, but not chat or leaderboard messages, so fetch those after every connect.
    loadLeaderboard();
    loadChat();
  }
}
