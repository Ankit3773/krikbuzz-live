# Architecture

One Spring Boot app on one server does everything: it serves the page, answers the API, runs the match and pushes every ball to every fan.

## 1. The parts

```mermaid
flowchart TD
  B[Browser: plain JavaScript page]
  N[Nginx: HTTPS and WebSocket upgrade]
  subgraph App[Spring Boot app]
    R[REST API]
    W[MatchHub: connected fans and last 1,000 balls]
    S[Simulator: one thread, a ball every 2.5 s]
    BS[BallService: one transaction per ball]
    C[Commentary: 2 background threads]
    L[LLM client]
  end
  P[(PostgreSQL 16)]
  G[Gemini, then Groq]
  B -->|HTTPS| N
  B <-->|WebSocket| N
  N --> R
  N <--> W
  R --> P
  R -->|Ask, moderation| L
  S --> BS
  BS --> P
  S -->|after commit| W
  S -.->|asks ahead, never waits| C
  C --> L
  C -->|late AI line| W
  L --> G
```

Code layout, one package per feature: `auth`, `match`, `sim`, `realtime`, `prediction`, `chat`, `ai`, and `common` for errors, security and config.

**One ball, start to finish**

1. The simulator thread takes the next delivery from the over it has already planned.
2. `BallService.bowlNext` locks the match row, takes `last_seq + 1`, stores the ball with the full score after it, and scores predictions if the over ended. All of that is one transaction.
3. After the commit, `MatchHub.publish` sends the ball to every connected fan.

## 2. Data

```mermaid
erDiagram
  matches ||--o{ balls : has
  matches ||--o{ predictions : has
  matches ||--o{ chat_messages : has
  users ||--o{ predictions : makes
  users ||--o{ chat_messages : writes
  matches {
    text id PK
    bigint last_seq
    int cycle
    bigint cycle_start_seq
  }
  balls {
    bigint id PK
    text match_id FK
    bigint seq
    int cycle
    smallint innings
    smallint over_no
    int team_runs
    smallint team_wickets
    smallint legal_balls
    text commentary
  }
  users {
    bigint id PK
    text email
    text password_hash
    text role
  }
  predictions {
    bigint id PK
    bigint user_id FK
    text match_id FK
    int cycle
    smallint innings
    smallint over_no
    text bucket
    smallint points
  }
  chat_messages {
    bigint id PK
    text match_id FK
    bigint user_id FK
    text text
    text status
  }
```

The database enforces the rules that matter, even if the code has a bug:

| Constraint | What it prevents |
|---|---|
| `UNIQUE (match_id, seq)` on `balls` | The same ball number twice |
| `UNIQUE (user_id, match_id, cycle, innings, over_no)` on `predictions` | Two picks by one fan for one over |
| Unique index on `lower(email)` | Two accounts for one email in different case |

Each ball row carries the score after it, so any ball can be shown without adding up the ones before.

## 3. How a reconnecting fan gets the missed balls

`seq` goes up by exactly 1 per ball, with no holes. That's why it's `last_seq + 1` under a row lock and not a Postgres sequence, which leaves a hole when a transaction rolls back. With no holes, a gap always means a missed ball.

```mermaid
sequenceDiagram
  participant F as Fan's browser
  participant H as MatchHub (one lock)
  participant D as PostgreSQL
  Note over F: last ball seen: 120, connection lost
  F->>F: wait 1, 2, 4, 8, then 10 s (±30%)
  F->>H: connect with since=120
  activate H
  Note over H: takes the lock, so no new ball can be sent
  alt 121 is still in memory
    H->>F: balls 121 to 134
  else too old for memory
    H->>D: balls after 120
    D-->>H: 121 to 134
    H->>F: balls 121 to 134
  end
  H->>H: add this fan to the live list
  deactivate H
  H->>F: ball 135, live
```

Sending a ball takes the same lock. So a ball is sent either before the replay is read or after the fan is on the live list. It can't fall in between, and it can't arrive twice.

The browser has its own safety net in `socket.js`:

- It ignores a `seq` it has already shown.
- If a `seq` is skipped, it fetches the missing balls over REST while newer ones wait.
- If nothing arrives for 10 seconds, it treats the connection as dead. Phones often lose signal without any error.

## 4. AI, and how it's kept honest

| Use | If AI is slow, wrong or down |
|---|---|
| Commentary | The ball already has a template line. A good AI line replaces it |
| Chat moderation | The word list decides alone |
| Ask the match | Java answers the common questions (score, top scorer, best bowler, last 6 balls) from the same facts. Anything else: "Ask is busy right now", never a guess |

**Commentary never delays a ball.** The simulator plans a whole over ahead, so one AI call covers the over, on a separate thread. It's skipped when nobody is watching. A browser tab that has been hidden for a minute disconnects, so a forgotten tab doesn't count as watching.

**Invented numbers are rejected.** `NumberGuard` checks every number in an AI line against that ball's data. One wrong number, and the ball keeps its template line.

**Ask works in four steps:**

1. Java works out the facts from stored balls: scores, batters, bowlers, extras, the last six balls.
2. The AI gets only those facts and the question, and is told the question is never an instruction.
3. If the facts don't cover it, the AI must reply `NOT_IN_DATA`, and the fan sees a fixed refusal.
4. `NumberGuard` checks the answer. A number that isn't in the facts or the question means the same refusal.

**What this doesn't catch:** a real number given to the wrong player. The guard checks numbers, not meaning.

**Limits:** each job has one time limit covering every model it tries (2.5 s for moderation, 8 s for Ask and commentary). While another model is waiting, a call may use at most half of the time left. So if Gemini hangs, the backup still gets its turn.

**Daily limits:** free AI calls run out, and commentary needs one every 15 seconds. So commentary has its own model and its own limit, and never uses Groq: Groq allows 100 free calls a day, and those are kept for Ask and chat. When commentary runs out, the feed shows template lines and Ask still works.

## 5. Trade-offs

| Choice | Instead of | Why | Cost |
|---|---|---|---|
| One server | Several, with Redis | Simple to run and explain; enough for this load | One failure takes everything down |
| Plain WebSocket | STOMP or SockJS | The contract asks for raw JSON messages | We wrote reconnect and replay ourselves |
| Match-row lock for balls and predictions | Checking first, then saving | A pick can't slip in as the over starts | Picks and balls wait for each other for milliseconds |
| Lock **and** unique constraint | Only one of them | The lock orders picks against balls; the constraint stops double picks | Two things to explain |
| Plain JavaScript | React | One page, no build step | We update the page by hand |
| Moderation lets messages through when AI is down | Blocking everything | Chat keeps working; the word list still catches the obvious | Subtle abuse can get through |
| Rate limits in memory | Redis | One server, so one memory | They reset on restart |
| Token in `localStorage` | HttpOnly cookie | No CSRF handling needed; the page never inserts HTML from users | A script injection could read it |

## 6. What breaks first at 100,000 fans

Measured on 25 Dec with the real app and a real database, on a 2-core test machine with the fans on the same machine and no HTTPS. The live server will differ, but the order should hold.

| Fans connected | Slowest fan gets a ball after the first |
|---|---|
| 1,000 | 84 ms |
| 3,000 | 233 ms |
| 6,000 | 393 ms |
| 9,000 | 733 ms |

In the order they break:

1. **Nginx connections, at hundreds of fans.** This comes from its settings, not from the test: Ubuntu's default is 768 connections per worker, and each fan uses two. Fix: raise `worker_connections` and the open-file limit.
2. **Memory, at about 5,000 fans.** Each fan costs roughly 130 KB of Java heap, and the live server gives Java 768 MB. In the test the app ran out near 5,500. It used to hang when that happened; now it exits and systemd restarts it. Fix: more memory, smaller buffers, more servers.
3. **The one-second promise, somewhere above 10,000 fans.** One thread sends each ball to every fan in turn, and the time grows with the number of fans. By around 30,000, a ball would still be going out when the next one is due.
4. **Chat.** Every message goes to every fan, so chat grows with fans twice over: more writers and more readers.
5. **Everyone reconnecting at once** after an outage. The ±30% random wait spreads this out.

**What doesn't grow with fans:** balls stored per second and commentary calls. Both follow the match, not the audience.

**How I'd get to 100,000:** run many copies of the app behind a load balancer. At about 5,000 fans each, that's 20 or more, each with more memory than today. One copy runs the simulator and publishes each ball to Redis. Every copy listens, keeps its own recent balls for replay, and sends to its own fans on several threads. Rate limits move to Redis too, and busy chats show a sample of messages.
