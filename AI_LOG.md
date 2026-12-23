# AI usage log

| Date | Task | Tool | What it produced | What was wrong | How I caught it | What I changed |
|---|---|---|---|---|---|---|
| 23 Dec | Scoring cases + ScoreCalculator | Claude | Expected values for the 15 cases, the scoring engine and the simulator | My first commit (e06dcca) was the blank template, mislabelled as hand-written | `git commit` said "nothing to commit": the file was unchanged | Had Claude fill the values from the rules, said so in the file, verified with 28 green tests |
| 22–23 Dec | Day 1–3 build: config, deploy scripts, schema, scoring, simulator, WebSocket hub, live page, load script, auth | Claude (claude.ai chat with access to my project folder) | Nearly all code, tests and scripts; I ran tests, committed and deployed | First run failed because Docker wasn't running; Claude couldn't compile Spring classes before I ran verify | ./mvnw verify on my Mac before every commit | Committed only after verify was green |
| 23 Dec | Predictions + leaderboard (V3, PredictionService, scoring, live leaderboard push, tests) | Claude | All of it, including the 10-thread duplicate test | Claude couldn't compile it before my verify run | ./mvnw verify on my Mac | Commit only after verify is green |
| 23 Dec | Predictions UI (login/signup dialog, predict card, live leaderboard) + scripts/smoke.sh | Claude | All of it | Claude couldn't open the page in a browser before I deployed | Clicked through the live page after deploy; ran smoke.sh against the live link | Fixed anything that failed before moving on |
