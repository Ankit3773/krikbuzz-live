// Small DOM helpers. Text always goes in with textContent, never innerHTML, so chat and names can't inject HTML.

export const el = (id) => document.getElementById(id);

export function make(tag, className = '', text = '') {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text) node.textContent = text;
  return node;
}

/**
 * Puts one card into a state. 'ready' shows its content; any other state shows a line of text instead,
 * and 'error' also shows the card's Retry button (if it has one).
 */
export function setState(card, state, text = '') {
  const line = el(`${card.id}-state`);
  line.textContent = text;
  line.hidden = state === 'ready';
  el(card.content).hidden = state !== 'ready';
  const retry = el(`${card.id}-retry`);
  if (retry) retry.hidden = state !== 'error';
}
