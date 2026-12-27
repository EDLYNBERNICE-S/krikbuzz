# Krikbuzz Live
Live cricket match centre. Java 21+, Spring Boot, native WebSockets, H2 (local) or Postgres.

## Setup
    mvn spring-boot:run
Open http://localhost:8080. The `demo` match starts automatically.
`.env.example` lists the variables. The app does not load a .env file: set them in your shell or host.
Leave DB_URL, DB_USER and DB_PASSWORD unset (not empty) to use the local H2 database.

## Test logins
- Fan: use Sign up on the page.
- Admin: created at startup from ADMIN_EMAIL and ADMIN_PASSWORD.

## Feature status
| Feature | Status |
|---|---|
| Signup, login, fan/admin roles | Done |
| Stored sequenced balls, scoreboard, WebSocket replay | Done |
| Predictions and leaderboard | Done; leaderboard refreshes on each ball |
| Chat, rate limit, moderation | Done; word list is the only check if the AI is unavailable |
| Ask the match | Score, players, current over, boundaries, extras, target; refuses other questions |
| AI commentary | Partial: batches of six while someone is watching, plain lines otherwise |
| Responsive UI, loading, empty and error states, keyboard and screen-reader basics | Done; not audited with a screen reader |
| Automated tests, 50-client load check | Not done |
| Redis scaling, innings summary, bonuses | Not done |

## Known limitations
- Free AI quotas are small, so fallbacks are common.
- A replay of more than 10,000 balls is sent in parts: the server closes the socket and the client reconnects.
- With H2 on a free host, data is lost on restart.
- Commentary is stored but has no endpoint to reload it.

## AI usage log
- Claude (Anthropic) wrote the code, web page, Dockerfile and first drafts of these documents from the problem statement.
- I ran it locally and reported build and runtime output back for fixes.
