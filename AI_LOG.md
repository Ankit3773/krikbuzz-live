# AI usage log

| Date | Task | Tool | What it produced | What was wrong | How I caught it | What I changed |
|---|---|---|---|---|---|---|
| 23 Dec | Scoring cases + ScoreCalculator | Claude | Expected values for the 15 cases, the scoring engine and the simulator | My first commit (e06dcca) was the blank template, mislabelled as hand-written | `git commit` said "nothing to commit": the file was unchanged | Had Claude fill the values from the rules, said so in the file, verified with 28 green tests |
| 22–23 Dec | Day 1–2 build (config, deploy scripts, schema, simulator, WebSocket hub, live page, load script) | Claude (claude.ai chat with access to my project folder) | Nearly all code, tests and scripts; I ran tests, committed and deployed | First test run failed: Docker wasn't running; Spring classes weren't compiled before I ran verify | ./mvnw verify on my Mac before every commit | Each step committed only after verify was green |
