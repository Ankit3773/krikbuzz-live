# Decisions

| Date | Decision | Alternatives | Why | Trade-off |
|---|---|---|---|---|
| 23 Dec | Live realtime check passed on the deployed link | Trusting the JUnit 50-client test alone | AccioJob tests the live link over Nginx + TLS, not localhost | — |
| 23 Dec | ws-load.mjs result: 50 clients, 47 balls (seq 21..67), 0 missed, 0 duplicates, max spread 60 ms (p95 14 ms); 10/10 reconnects gapless | — | Proof for M3 (20 points) | One run on one evening; repeat on 27 Dec |
