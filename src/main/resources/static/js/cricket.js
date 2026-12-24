// Cricket wording and rules shared by the scoreboard, the feed and the predict card. Pure functions, no DOM.

const BALLS_PER_OVER = 6;
const MAX_BALLS = 120;

export const inningsKey = (ball) => `${ball.cycle}:${ball.innings}`;
export const overKey = (ball) => `${ball.cycle}:${ball.innings}:${ball.over}`;

/** "3.4" → 22 legal balls. */
export function legalBalls(overs) {
  const [whole, part] = overs.split('.').map(Number);
  return whole * BALLS_PER_OVER + (part || 0);
}

export const ballsLeft = (score) => MAX_BALLS - legalBalls(score.overs);

/** Same end-of-innings rule as the server: 10 wickets, 20 overs, or target reached. */
export function inningsEnded(score) {
  return score.wickets >= 10 || ballsLeft(score) <= 0 || (score.target != null && score.runs >= score.target);
}

export function overEnded(ball) {
  return (ball.legal && ball.ballInOver === BALLS_PER_OVER) || inningsEnded(ball.score);
}

/** What happened: short text for the chip, words for screen readers, and a class for the colour. */
export function outcome(ball) {
  if (ball.wicket) return { short: 'W', words: 'Wicket', cls: 'out' };
  if (ball.extraType === 'WIDE') return { short: 'wd', words: 'Wide', cls: 'extra' };
  if (ball.extraType === 'NO_BALL') return { short: 'nb', words: 'No ball', cls: 'extra' };
  if (ball.runs === 6) return { short: '6', words: 'Six', cls: 'six' };
  if (ball.runs === 4) return { short: '4', words: 'Four', cls: 'four' };
  if (ball.runs === 0) return { short: '•', words: 'No run', cls: 'dot' };
  return { short: String(ball.runs), words: ball.runs === 1 ? '1 run' : `${ball.runs} runs`, cls: 'run' };
}

/** The line under the score: what the chasing side needs, or how the innings or match ended. Empty while innings 1 is on. */
export function situation(ball, teams) {
  const s = ball.score;
  if (ball.innings === 1) {
    return inningsEnded(s) ? `Innings over. ${teams.b} need ${s.runs + 1} to win.` : '';
  }
  const need = s.target - s.runs;
  if (need <= 0) return `${teams.b} won by ${plural(10 - s.wickets, 'wicket')}`;
  if (inningsEnded(s)) return need === 1 ? 'Match tied' : `${teams.a} won by ${plural(need - 1, 'run')}`;
  return `Target ${s.target}. Need ${plural(need, 'run')} from ${plural(ballsLeft(s), 'ball')}.`;
}

export function plural(n, word) {
  return `${n} ${word}${n === 1 ? '' : 's'}`;
}
