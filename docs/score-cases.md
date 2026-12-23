# Scoring cases — expected values written by hand (no AI)

Fill every `?` yourself from cricket rules, with pen and paper. These numbers become the ScoreCalculator tests exactly as written.

Rules used:
- A wide or no-ball = 1 extra run, not a legal ball, and no strike change.
- Odd batter runs swap strike.
- After the 6th legal ball of an over, strike swaps.
- After a wicket, the next batter takes strike (and next batter moves on by one).
- An innings ends at 10 wickets, at 120 legal balls, or when runs ≥ target.

State notation: `runs/wickets/legalBalls · target · striker,nonStriker,nextBatter`.

| # | Start state | Delivery | Expected: runs/wkts/legalBalls · striker,nonStriker,next · overs text · overComplete · inningsComplete |
|---|---|---|---|
| 1 | 0/0/0 · none · 0,1,2 | dot | ? |
| 2 | 0/0/0 · none · 0,1,2 | 1 run | ? |
| 3 | 10/0/7 · none · 0,1,2 | four | ? |
| 4 | 10/0/7 · none · 0,1,2 | six | ? |
| 5 | 10/0/7 · none · 0,1,2 | wide | ? |
| 6 | 10/0/7 · none · 0,1,2 | no-ball | ? |
| 7 | 10/1/8 · none · 0,1,3 | wicket (bowled) | ? |
| 8 | 20/1/11 · none · 0,1,3 | dot (6th legal ball of the over) | ? |
| 9 | 20/1/11 · none · 0,1,3 | 1 run (6th legal ball) | ? |
| 10 | 20/1/11 · none · 0,1,3 | wide (after 5 legal balls) | ? |
| 11 | oversText(22) = ? · runRate(45, 22) = ? (2 decimals) · runRate(0, 0) = ? | | |
| 12 | 150/9/100 · none · 4,10,11 | wicket | ? |
| 13 | 160/5/119 · none · 3,6,7 | dot | ? |
| 14 | 148/3/80 · 151 · 2,4,5 | four | ? |
| 15 | 150/3/80 · 151 · 2,4,5 | wide | ? |
