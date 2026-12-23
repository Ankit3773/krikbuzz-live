# Decisions

| Date | Decision | Alternatives | Why | Trade-off |
|---|---|---|---|---|
| 23 Dec | Live realtime check passed on the deployed link | Trusting the JUnit 50-client test alone | AccioJob tests the live link over Nginx + TLS, not localhost | — |
| 23 Dec | ws-load.mjs result: 50 clients, 47 balls (seq 21..67), 0 missed, 0 duplicates, max spread 60 ms (p95 14 ms); 10/10 reconnects gapless | — | Proof for M3 (20 points) | One run on one evening; repeat on 27 Dec |
| 23 Dec | Predictions take the same match-row lock (SELECT … FOR UPDATE) as bowling a ball; an over locks when its first ball is stored | A time-based lock, or a check without the lock | Without the lock a prediction can slip in after the over's first ball commits; the UNIQUE(user, match, cycle, innings, over) constraint is the second guard against duplicates | Fans can't predict while a ball is being stored (milliseconds) |
| 23 Dec | Over points: 10 exact bucket, 3 for the bucket next to it, 0 two apart; leaderboard is the top 20 by total points with ties sharing a rank | Points by run distance | Matches the brief's "next one" rule and is easy to explain | Unscored predictions (an over never bowled) don't count |
| 23 Dec | Frontend keeps the JWT in localStorage; all page text written with textContent, never innerHTML | HttpOnly cookie | Cookie auth would need CSRF protection on every POST; with no innerHTML there's no easy script injection to steal the token | A successful XSS could read the token; tokens expire after 12 h |
| 23 Dec | "Your picks" on the page are kept in memory and scored in the browser for display; the leaderboard (from the server) is the source of truth | A GET /my-predictions endpoint | Saves an endpoint on a short deadline | Picks disappear from the card on reload; points still count on the leaderboard |
