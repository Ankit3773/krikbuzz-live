// Top 20 fans. Loaded on every (re)connect, then replaced live after each over that had predictions.
import { api, MATCH_ID } from './api.js';
import { getSession, onSessionChange } from './auth.js';
import { el, make, setState } from './dom.js';

const CARD = { id: 'lb', content: 'lb' };
let board = null; // null = never loaded

export function initLeaderboard() {
  el('lb-retry').addEventListener('click', loadLeaderboard);
  onSessionChange(() => { if (board) showLeaderboard(board); });
}

export async function loadLeaderboard() {
  if (!board) setState(CARD, 'loading', 'Loading the leaderboard…');
  try {
    showLeaderboard((await api(`/api/matches/${MATCH_ID}/leaderboard`)).leaderboard);
  } catch {
    if (!board) setState(CARD, 'error', "The leaderboard couldn't be loaded.");
  }
}

export function showLeaderboard(entries) {
  board = entries;
  if (entries.length === 0) {
    setState(CARD, 'empty', 'No points yet. Predict an over to get on the board.');
    return;
  }
  const myId = getSession()?.user.id;
  el('lb-body').replaceChildren(...entries.map((entry) => {
    const mine = entry.userId === myId;
    const row = make('tr', mine ? 'me' : '');
    row.append(make('td', '', String(entry.rank)), make('td', 'fan', mine ? `${entry.name} (you)` : entry.name),
      make('td', 'num', String(entry.points)));
    return row;
  }));
  setState(CARD, 'ready');
}
