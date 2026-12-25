// The live connection. It guarantees that every ball reaches onBall exactly once and in seq order:
// - balls already seen are ignored (seq <= lastSeq);
// - a gap (seq > lastSeq + 1) is filled over REST while newer balls wait in a queue;
// - after any break it reconnects with since=lastSeq, and the server replays what was missed;
// - a tab that has been hidden for a minute disconnects, and catches up the same way when it's shown again.
import { api, MATCH_ID } from './api.js';

const RETRY_SECONDS = [1, 2, 4, 8, 10]; // then every 10 s
const JITTER = 0.3; // ±30 %, so thousands of fans don't all reconnect in the same instant
const HIDDEN_MS = 60000; // the server pays for AI commentary while anyone is connected, so a forgotten tab must leave
const SILENCE_MS = 10000; // a ball comes every 2.5 s; 10 s of nothing means the connection is dead

let lastSeq = 0;
let handlers = {};
let onBall = () => {};
let onState = () => {};
let socket = null;
let retryTimer = 0;
let hiddenTimer = 0;
let paused = false;
let attempt = 0;
let lastHeard = 0;
let filling = false;
let waiting = [];

/** handlers: { type: (message) => ... } for every non-ball message. onState gets 'live' or 'reconnecting'. */
export function startSocket(options) {
  ({ lastSeq, handlers, onBall, onState } = options);
  connect();
  setInterval(checkSilence, 2000);
  window.addEventListener('offline', () => lost());
  window.addEventListener('online', () => reconnectNow());
  document.addEventListener('visibilitychange', onVisibility);
  if (document.visibilityState === 'hidden') onVisibility(); // opened in a background tab
}

function onVisibility() {
  clearTimeout(hiddenTimer);
  if (document.visibilityState === 'hidden') {
    hiddenTimer = setTimeout(pause, HIDDEN_MS);
  } else {
    paused = false;
    if (!isHealthy()) reconnectNow();
  }
}

/** Nobody is looking: disconnect, and don't try again until the tab is shown. */
function pause() {
  paused = true;
  clearTimeout(retryTimer);
  drop();
}

function connect() {
  clearTimeout(retryTimer);
  drop(); // never more than one socket
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  const current = new WebSocket(`${scheme}://${location.host}/ws?matchId=${MATCH_ID}&since=${lastSeq}`);
  socket = current;
  lastHeard = Date.now();
  current.onopen = () => {
    lastHeard = Date.now();
    onState('live');
  };
  current.onmessage = (event) => {
    lastHeard = Date.now();
    attempt = 0; // only a working connection resets the backoff, not one that opens and dies
    receive(event.data);
  };
  current.onclose = () => lost();
}

/** Forgets the current socket. Its handlers are removed first, so a late event from it can't do anything. */
function drop() {
  if (!socket) return;
  socket.onopen = socket.onmessage = socket.onclose = null;
  socket.close();
  socket = null;
}

function lost() {
  drop();
  if (paused) return;
  onState('reconnecting');
  clearTimeout(retryTimer);
  const seconds = RETRY_SECONDS[Math.min(attempt, RETRY_SECONDS.length - 1)];
  attempt += 1;
  retryTimer = setTimeout(connect, seconds * 1000 * (1 - JITTER + Math.random() * 2 * JITTER));
}

function reconnectNow() {
  if (paused) return;
  attempt = 0;
  connect();
}

function isHealthy() {
  return socket?.readyState === WebSocket.OPEN && Date.now() - lastHeard < SILENCE_MS;
}

/** A phone that loses signal often gets no close event at all: the socket just goes quiet. */
function checkSilence() {
  if (socket && Date.now() - lastHeard >= SILENCE_MS) lost();
}

function receive(text) {
  let message;
  try { message = JSON.parse(text); } catch { return; }
  if (message.type === 'ball') receiveBall(message);
  else handlers[message.type]?.(message);
}

function receiveBall(ball) {
  if (ball.seq <= lastSeq) return; // already shown
  if (filling) {
    waiting.push(ball);
  } else if (lastSeq > 0 && ball.seq > lastSeq + 1) {
    waiting.push(ball);
    fillGap();
  } else {
    show(ball);
  }
}

function show(ball) {
  if (ball.seq <= lastSeq) return;
  lastSeq = ball.seq;
  onBall(ball);
}

async function fillGap() {
  filling = true;
  try {
    const { balls } = await api(`/api/matches/${MATCH_ID}/balls?since=${lastSeq}`);
    balls.forEach(show);
    waiting.forEach(show); // arrived in order while we were fetching; anything already shown is skipped
    waiting = [];
    filling = false;
  } catch {
    // Can't fill it now: drop the queue and reconnect. The server replays everything after lastSeq.
    waiting = [];
    filling = false;
    lost();
  }
}
