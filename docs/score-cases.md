# Scoring cases — expected values for ScoreCalculator

Expected values were worked out from the rules below by Claude (AI) on 23 Dec 2026, at my request, and checked against the implementation. ScoreCalculatorTest uses them exactly as written here.

Rules used:
- A wide or no-ball = 1 extra run, not a legal ball, and no strike change.
- Odd batter runs swap strike.
- After the 6th legal ball of an over, strike swaps.
- After a wicket, the next batter takes strike (and next batter moves on by one).
- An innings ends at 10 wickets, at 120 legal balls, or when runs ≥ target.

State notation: `runs/wickets/legalBalls · target · striker,nonStriker,nextBatter`.

| # | Start state | Delivery | Expected: runs/wkts/legalBalls · striker,nonStriker,next · overs text · overComplete · inningsComplete |
|---|---|---|---|
| 1 | 0/0/0 · none · 0,1,2 | dot | 0/0/1 · 0,1,2 · 0.1 · no · no |
| 2 | 0/0/0 · none · 0,1,2 | 1 run | 1/0/1 · 1,0,2 · 0.1 · no · no |
| 3 | 10/0/7 · none · 0,1,2 | four | 14/0/8 · 0,1,2 · 1.2 · no · no |
| 4 | 10/0/7 · none · 0,1,2 | six | 16/0/8 · 0,1,2 · 1.2 · no · no |
| 5 | 10/0/7 · none · 0,1,2 | wide | 11/0/7 · 0,1,2 · 1.1 · no · no |
| 6 | 10/0/7 · none · 0,1,2 | no-ball | 11/0/7 · 0,1,2 · 1.1 · no · no |
| 7 | 10/1/8 · none · 0,1,3 | wicket (bowled) | 10/2/9 · 3,1,4 · 1.3 · no · no |
| 8 | 20/1/11 · none · 0,1,3 | dot (6th legal ball of the over) | 20/1/12 · 1,0,3 · 2.0 · yes · no |
| 9 | 20/1/11 · none · 0,1,3 | 1 run (6th legal ball) | 21/1/12 · 0,1,3 · 2.0 · yes · no (odd run swaps, over end swaps back) |
| 10 | 20/1/11 · none · 0,1,3 | wide (after 5 legal balls) | 21/1/11 · 0,1,3 · 1.5 · no · no |
| 11 | oversText(22) = 3.4 · runRate(45, 22) = 12.27 (2 decimals) · runRate(0, 0) = 0.00 | | |
| 12 | 150/9/100 · none · 4,10,11 | wicket | 150/10/101 · 11,10,12 · 16.5 · no · yes (all out) |
| 13 | 160/5/119 · none · 3,6,7 | dot | 160/5/120 · 6,3,7 · 20.0 · yes · yes (20 overs) |
| 14 | 148/3/80 · 151 · 2,4,5 | four | 152/3/81 · 2,4,5 · 13.3 · no · yes (target reached) |
| 15 | 150/3/80 · 151 · 2,4,5 | wide | 151/3/80 · 2,4,5 · 13.2 · no · yes (target reached by an extra) |
