# Architecture
```mermaid
flowchart LR
  Sim[Simulator, every 2 s] --> Hub
  Hub -->|save, then queue| DB[(H2 / Postgres)]
  Hub -->|WebSocket| Web[Web page]
  Web -->|REST| API[Auth, predictions, chat, ask]
  API --> DB
  API --> LLM[LLM provider]
  Com[Commentary worker] --> DB
  Com --> LLM
  Com --> Hub
```

## Data model
- balls(match_id, seq, game, innings, over_no, ball_no, batter, bowler, runs, extra, wicket)
- users(id, email, name, role, pass_hash), sessions(token, user_id, expires)
- predictions(match_id, game, innings, over_no, user_id, bucket): primary key stops double predictions
- chat(match_id, at_ms, name, body), commentary(match_id, seq, body)

The score is derived from stored balls. Wides and no-balls are not legal balls.

## Ordering
Publishing and connecting share one lock. A new client has the missed balls queued before it joins the live list, so there is no gap or duplicate. Each client has its own queue and virtual thread, so a slow phone does not delay others.

## Grounding
Ask: Java computes fact sentences; the model only picks which one answers. Otherwise the app says it can't answer.
Commentary: a model line containing a number (outside player names) is replaced by a plain line. Numbers written as words are not checked.

## Trade-offs
- One server instance: the lock and rate limiter are in memory.
- H2 is simple locally; Postgres is needed for lasting data.

## At 100,000 fans
The single instance breaks first: memory and sockets for 100,000 queues and threads, and fan-out inside one lock. Each page also fetches score, next over and leaderboard after every ball, which would overload the database. Next steps: send the score in the ball message, cache the leaderboard, and run several hubs behind Redis pub/sub.
