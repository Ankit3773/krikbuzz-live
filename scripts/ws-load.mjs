// Live realtime check: node scripts/ws-load.mjs <ws-or-wss-base-url> [clients=50] [seconds=120]
// Phase 1: N fans connected; every ball must reach every fan, with the spread between first and last fan < 1 s.
// Phase 2: 10 fans drop for 10 s and reconnect with since=<their last seq>; they must get every missed ball, no gaps, no duplicates.
import WebSocket from 'ws';

const [base, clientsArg = '50', secondsArg = '120'] = process.argv.slice(2);
if (!base) {
  console.error('Usage: node scripts/ws-load.mjs <ws-or-wss-base-url> [clients=50] [seconds=120]');
  process.exit(2);
}
const CLIENTS = Number(clientsArg);
const SECONDS = Number(secondsArg);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function openClient(id, since) {
  const url = `${base}/ws?matchId=demo${since != null ? `&since=${since}` : ''}`;
  const client = { id, socket: new WebSocket(url), seen: new Map(), duplicates: 0, lastSeq: since ?? null, firstSeq: null, maxDelayMs: 0 };
  client.socket.on('message', (data) => {
    const now = Date.now();
    const msg = JSON.parse(data.toString());
    if (msg.type !== 'ball') return;
    if (client.seen.has(msg.seq)) { client.duplicates++; return; }
    client.seen.set(msg.seq, now);
    client.firstSeq ??= msg.seq;
    client.lastSeq = Math.max(client.lastSeq ?? 0, msg.seq);
    client.maxDelayMs = Math.max(client.maxDelayMs, now - Date.parse(msg.ts));
  });
  client.opened = new Promise((resolve, reject) => {
    client.socket.once('open', resolve);
    client.socket.once('error', reject);
  });
  return client;
}

function percentile(values, p) {
  if (values.length === 0) return 0;
  const sorted = [...values].sort((a, b) => a - b);
  return sorted[Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)];
}

let failed = false;

// ---- Phase 1
console.log(`Phase 1: ${CLIENTS} clients for ${SECONDS}s against ${base}`);
const clients = Array.from({ length: CLIENTS }, (_, i) => openClient(i));
await Promise.all(clients.map((c) => c.opened));
console.log('All clients connected.');
const measureFrom = Date.now();
await sleep(SECONDS * 1000);

// Count only balls bowled after every client was connected, up to the last ball every client could have received.
const startSeq = Math.max(...clients.map((c) => Math.min(...[...c.seen].filter(([, t]) => t >= measureFrom).map(([s]) => s), Infinity)));
const endSeq = Math.min(...clients.map((c) => c.lastSeq ?? 0));
let missedClients = 0;
let duplicates = 0;
const spreads = [];
for (let seq = startSeq; seq <= endSeq; seq++) {
  const times = clients.map((c) => c.seen.get(seq)).filter((t) => t != null);
  if (times.length) spreads.push(Math.max(...times) - Math.min(...times));
}
for (const c of clients) {
  duplicates += c.duplicates;
  for (let seq = startSeq; seq <= endSeq; seq++) {
    if (!c.seen.has(seq)) { missedClients++; break; }
  }
}
const ballsChecked = Math.max(0, endSeq - startSeq + 1);
const maxSpread = Math.max(0, ...spreads);
console.log(`Balls checked: ${ballsChecked} (seq ${startSeq}..${endSeq})`);
console.log(`Clients that missed a ball: ${missedClients}`);
console.log(`Duplicates: ${duplicates}`);
console.log(`Spread first→last client per ball: max ${maxSpread} ms, p95 ${percentile(spreads, 95)} ms`);
console.log(`Max (receive − ball.ts): ${Math.max(...clients.map((c) => c.maxDelayMs))} ms (includes clock difference between server and this machine)`);
if (ballsChecked === 0 || missedClients > 0 || duplicates > 0 || maxSpread >= 1000) failed = true;

// ---- Phase 2
console.log('Phase 2: 10 clients disconnect for 10s, then reconnect with since=<last seq>');
const dropped = clients.slice(0, 10);
const resumeFrom = dropped.map((c) => c.lastSeq);
dropped.forEach((c) => c.socket.close());
await sleep(10_000);
const rejoined = dropped.map((c, i) => openClient(100 + i, resumeFrom[i]));
await Promise.all(rejoined.map((c) => c.opened));
await sleep(20_000);
let replayProblems = 0;
rejoined.forEach((c, i) => {
  const seqs = [...c.seen.keys()].sort((a, b) => a - b);
  const contiguous = seqs.length > 0 && seqs[0] === resumeFrom[i] + 1 && seqs.every((s, j) => j === 0 || s === seqs[j - 1] + 1);
  if (!contiguous || c.duplicates > 0) {
    replayProblems++;
    console.log(`  client ${c.id}: resumed after ${resumeFrom[i]}, got ${seqs[0]}..${seqs.at(-1)} (${seqs.length} balls, ${c.duplicates} duplicates)`);
  }
});
console.log(`Reconnected clients with a gap or duplicate: ${replayProblems} of ${rejoined.length}`);
if (replayProblems > 0) failed = true;

[...clients.slice(10), ...rejoined].forEach((c) => c.socket.close());
console.log(failed ? 'RESULT: FAIL' : 'RESULT: PASS');
process.exit(failed ? 1 : 0);
