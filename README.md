# Krikbuzz Live

A real-time cricket match centre. A simulated T20 match bowls a ball every 2.5 seconds, all day. Fans watch it live, predict each over, chat, and ask questions answered from the match's own data.

Java 21, Spring Boot 4.1, PostgreSQL 16, plain JavaScript, one server. Built for AccioJob India AI Open, Round 2 (Full Stack · Build).

**Live:** https://krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com

How it works inside: [ARCHITECTURE.md](ARCHITECTURE.md). The brief and the API contract: [REQUIREMENTS.md](REQUIREMENTS.md).

## Test logins

| Role | Email | Password |
|---|---|---|
| Admin | `admin@krikbuzz.test` | `KbAdmin#2026live` |
| Fan | `fan@krikbuzz.test` | `KbFan#2026live` |

Watching and asking need no login. Predicting and chatting do. Anyone can sign up, and a new account is always a fan.

## Feature status

| Item | Status | How to check it |
|---|---|---|
| M1 Auth and roles | Done | A fan gets 403 on `/simulate`, the admin gets 200, no login gets 401 |
| M2 Live feed | Done | The scoreboard changes every 2.5 s and matches `GET /api/matches` |
| M3 Realtime and replay | Done | `node scripts/ws-load.mjs wss://HOST`, or go offline for 20 s and come back: no ball is missing |
| M4 Predictions and leaderboard | Done | Predict the next over; points and the leaderboard update when it ends |
| M5 Chat | Done | The 6th message within 10 s gets 429; abuse gets 422 |
| M6a AI commentary | Done | Lines marked "AI" in the feed. Without AI, a template line is used |
| M6b Ask the match | Done | "Who is the top scorer?" is answered; "Who will win?" is refused |
| M7 Product quality | Done | Works at 320 px and up, by keyboard alone, with loading, empty and error states |
| Bonus: voice "Ask the match" | Done | The mic button next to the question box, in browsers with speech recognition |
| G1 Redis across 2 instances | Not built | Explained in [ARCHITECTURE.md](ARCHITECTURE.md#6-what-breaks-first-at-100000-fans) |
| G2 AI innings summary | Not built | Cut to protect the required items |

## Run it locally

You need Java 21 and Docker.

```bash
docker run --name krikbuzz-db -e POSTGRES_USER=krikbuzz -e POSTGRES_PASSWORD=krikbuzz -e POSTGRES_DB=krikbuzz -p 5432:5432 -d postgres:16
cp .env.example .env
echo "JWT_SECRET=$(openssl rand -hex 32)" >> .env
set -a; . ./.env; set +a
./mvnw spring-boot:run
```

Open http://localhost:8080. The AI keys are optional: without them you get template commentary, word-list moderation, and Ask answers only common questions, such as the score.

## API

Set these first. The token comes from the fan login.

```bash
H=https://krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com
TOKEN=$(curl -s $H/api/auth/login -H 'Content-Type: application/json' -d '{"email":"fan@krikbuzz.test","password":"KbFan#2026live"}' | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
```

**Health**

```bash
curl -s $H/api/health
```
`{"status":"ok"}`

**Sign up** (201; 409 if the email is taken) and **log in** (200; 401 if wrong) return the same shape

```bash
curl -s $H/api/auth/signup -H 'Content-Type: application/json' -d '{"email":"asha@example.com","password":"at-least-8","name":"Asha"}'
```
`{"token":"eyJ...","user":{"id":3,"email":"asha@example.com","name":"Asha","role":"FAN"}}`

**Matches**

```bash
curl -s $H/api/matches
```
`{"matches":[{"id":"demo","title":"...","teamA":"Mumbai Mavericks","teamB":"Delhi Dynamos","lastSeq":1234,"score":{"runs":45,"wickets":2,"overs":"3.4","runRate":12.27,"target":null}}]}`

**Balls after a seq**, oldest first

```bash
curl -s "$H/api/matches/demo/balls?since=0"
```
`{"balls":[{"type":"ball","seq":1,"over":0,"ballInOver":1,"runs":4,...}]}`

**Live socket**: replays every ball after `since`, then sends each new one

```bash
npx wscat -c "wss://krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com/ws?matchId=demo&since=0"
```

**Predict an over** (201; 409 if it has started, isn't in the current innings, or you already picked it). `over` counts from 0

```bash
curl -s $H/api/matches/demo/predictions -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"innings":1,"over":19,"bucket":"6-10"}'
```
`{"id":7,"innings":1,"over":19,"bucket":"6-10","status":"OPEN"}`

**Leaderboard**

```bash
curl -s $H/api/matches/demo/leaderboard
```
`{"leaderboard":[{"rank":1,"userId":3,"name":"Asha","points":13}]}`

**Chat** (201; 422 if blocked; 429 with `Retry-After` if too fast) and its history

```bash
curl -s $H/api/matches/demo/chat -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"text":"What a cover drive!"}'
curl -s "$H/api/matches/demo/chat?limit=50"
```
`{"id":12,"userName":"Test Fan","text":"What a cover drive!","ts":"2026-12-25T10:00:00Z"}`

**Ask the match**, no login needed

```bash
curl -s $H/api/matches/demo/ask -H 'Content-Type: application/json' -d '{"question":"What is the score?"}'
```
`{"answer":"..."}`

**Bowl balls now**, admin only (use the admin's token; 1 to 30 balls)

```bash
curl -s $H/api/matches/demo/simulate -H "Authorization: Bearer $ADMIN_TOKEN" -H 'Content-Type: application/json' -d '{"balls":6}'
```
`{"bowled":6,"lastSeq":1240}`

Every error is `application/problem+json` with a `detail` you can show to a person. Bad input is always a 4xx.

## Testing

| What | Command |
|---|---|
| Unit and integration tests, on a real PostgreSQL in Docker | `./mvnw verify` |
| 21 checks on the live site | `./scripts/smoke.sh` |
| Breaks three key lines on purpose; their tests must fail | `./scripts/mutation-check.sh` |
| Whether each AI model answers, from the server | `ssh azureuser@HOST 'sudo bash -s' < scripts/ai-check.sh` |
| 50 fans for 2 minutes, then 10 of them drop and reconnect | `cd scripts && npm install && node ws-load.mjs wss://HOST` |

Load test on the live site, 26 Dec: 50 fans, 48 balls, none missed, none twice. The last fan got each ball at most 24 ms after the first. All 10 reconnects were complete.

No test calls a real AI. A fake one stands in, so tests can make it slow, wrong or silent.

## Assumptions

- "3 points for the next one" means the range next to the right one.
- `over` counts from 0, as in "3.4", which is ball 4 of over index 3.
- You can predict any over of the current innings that hasn't started.
- `6-10` and `6–10` (with an en dash) are both accepted.
- When a match ends, a new one starts. `seq` never resets, and the leaderboard adds up all matches.
- A reconnecting fan is sent balls from the current and previous match only.
- Simplified cricket: no free hits, byes, leg byes or run-outs.
- Signup checks that an email looks right, not that it exists. The contract returns a token straight away, which leaves no room for a verification step.

## AI usage

Full log, task by task: [AI_LOG.md](AI_LOG.md).

- **What AI did.** I used Claude for the plan, nearly all of the code, the tests, the scripts and the first draft of these docs. The expected values in the scoring tests are Claude's too.
- **What I did.** I ran and checked every build, made every commit and deployment, set up the AI keys on the server, tried the live site by hand, and reported what broke.
- **Where AI was wrong.** Five examples, all in [BUGS.md](BUGS.md):
  - Moderation was limited to 5 output tokens, so it would always have come back empty.
  - It miscounted a batter's balls in a test. The code was right and the test was wrong.
  - Leaderboard messages were sent after every over, which broke the replay test.
  - The smoke test failed on macOS because of its older bash.
  - A password over 72 bytes returned a 500.
- **Where the product doesn't use AI.** Scoring, ball order, locking, login, rate limits, points and match statistics are plain Java. AI only writes words and flags abuse, and everything still works without it.

## Known limits

- **Ask checks numbers, not meaning.** Any number that isn't in the match data is refused, but the AI could still attach a real number to the wrong player.
- **One server.** Rate limits and the list of connected fans are in memory, so they reset on a restart. Balls, points and chat are in the database.
- **Your picks list** is lost on a page reload. The points still count on the leaderboard.
- **Subtle abuse** can get through chat while both AI providers are down. The word list still works.
- **Voice** depends on the browser. The mic button is hidden where speech recognition isn't supported.

## Privacy

- Google may use text sent on Gemini's free tier. The match data is invented, but **chat messages and questions are sent to Gemini, or to Groq if Gemini fails**.
- For voice questions, the browser may send the audio to its maker to turn it into text.
- Passwords are stored only as BCrypt hashes.
