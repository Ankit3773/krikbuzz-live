# Bugs

| Date | Symptom | Root cause | Fix | Test that covers it | Commit |
|---|---|---|---|---|---|
| 23 Dec | WebSocketReplayFromDatabaseTest failed: "Cannot map null into type long (BallDto.seq)" | Every finished over pushed a `leaderboard` message, even with no predictions; the test reads every socket message as a ball | Push the leaderboard only when the finished over had scored predictions | WebSocketReplayFromDatabaseTest (no predictions → balls only); PredictionApiTest scoring test (prediction → push) | this commit |
| 23 Dec | (Caught before deploy) Moderation would always come back empty | max_tokens 5 for MODERATION; Gemini 3.x and gpt-oss count thinking tokens against max_tokens, so the reply is cut before "ALLOW"/"BLOCK" | Caps raised: moderation 200, ask 500, commentary 1500, summary 800 | Live check after keys: a borderline message gets an LLM verdict in the logs (`llm provider=... job=MODERATION ok`) | this commit |
| 23 Dec | StatsServiceTest failed: A2 balls faced expected 4, was 5 | The test's hand count was wrong (missed the wicket ball 1.2); the code was right | Fixed the expected value and the comment | StatsServiceTest | this commit |
