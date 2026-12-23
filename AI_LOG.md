# AI usage log

| Date | Task | Tool | What it produced | What was wrong | How I caught it | What I changed |
|---|---|---|---|---|---|---|
| 23 Dec | Scoring cases + ScoreCalculator | Claude | Expected values for the 15 cases, the scoring engine and the simulator | My first commit (e06dcca) was the blank template, mislabelled as hand-written | `git commit` said "nothing to commit": the file was unchanged | Had Claude fill the values from the rules, said so in the file, verified with 28 green tests |
