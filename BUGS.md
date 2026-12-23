# Bugs

| Date | Symptom | Root cause | Fix | Test that covers it | Commit |
|---|---|---|---|---|---|
| 23 Dec | WebSocketReplayFromDatabaseTest failed: "Cannot map null into type long (BallDto.seq)" | Every finished over pushed a `leaderboard` message, even with no predictions; the test reads every socket message as a ball | Push the leaderboard only when the finished over had scored predictions | WebSocketReplayFromDatabaseTest (no predictions → balls only); PredictionApiTest scoring test (prediction → push) | this commit |
