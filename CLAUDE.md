# Krikbuzz Live — rules for Claude Code

## What this is
AccioJob India AI Open, Round 2 (Full Stack · Build): a real-time cricket match centre.
The brief and the exact API contract are in REQUIREMENTS.md. The design is fixed: implement it, don't redesign it.

## Stack (fixed)
- Java 21, Spring Boot 4.1.x, Maven wrapper (./mvnw). Spring Framework 7, Spring Security 7, Spring Data JPA.
- PostgreSQL 16 + Flyway (spring-boot-starter-flyway + flyway-database-postgresql), ddl-auto=validate.
  One migration per feature: V1 matches+balls, V2 users, V3 predictions, V4 chat, V5 innings_summaries.
  Never edit a migration that has been deployed; add a new one.
- Jackson 3: tools.jackson.* (inject tools.jackson.databind.json.JsonMapper). Annotations stay com.fasterxml.jackson.annotation.*
- WebSocket: spring-boot-starter-websocket, a plain TextWebSocketHandler at /ws.
- JWT: jjwt, HS256. Passwords: BCrypt.
- Frontend: plain HTML/CSS/JavaScript ES modules in src/main/resources/static. No build step.
- LLM: OpenAI-compatible chat completions called with Spring RestClient (Gemini first, Groq backup).
- Tests: JUnit 5, Spring Boot test, Testcontainers PostgreSQL (keep the generated TestcontainersConfiguration).
  Use @MockitoBean, never @MockBean. No H2.

## Never
- STOMP, SockJS, @MessageMapping, @EnableWebSocketMessageBroker.
- Spring Boot 3-only APIs or starter names (spring-boot-starter-web → spring-boot-starter-webmvc).
- Lombok, field injection (use constructor injection), Spring AI, any AI SDK.
- React, TypeScript, npm builds or CDN libraries in the frontend. innerHTML with user or API data (use textContent).
- Returning JPA entities from controllers (DTOs are Java records).
- Secrets in code, YAML, tests or git (read them from env vars).
- Changing the contract in REQUIREMENTS.md (paths, field names, status codes).
- Running git commit. I review and commit myself.

## Code layout
package com.krikbuzz: common/ (errors, config, security, clock), auth/, match/, sim/, realtime/, prediction/, chat/, ai/.
Each feature: controller → service → repository.
Errors: one @RestControllerAdvice returning ProblemDetail (application/problem+json). Bad input never returns 500.
Time: inject java.time.Clock; store timestamptz / Instant.
Config: typed @ConfigurationProperties under the prefix "krikbuzz".
In tests the simulator is disabled (krikbuzz.simulator.enabled=false); tests bowl balls by calling the simulator directly.

## How we work
1. One unit of work per request. For anything bigger than one class, show a short plan first and wait for my OK.
2. Write the tests the request lists. Run ./mvnw test (Docker Desktop is running). Fix until green.
3. At the end: list the files changed, explain each new class in 3 lines, list every assumption you made,
   suggest a commit message (what + why), then stop.
4. If a request conflicts with REQUIREMENTS.md or these rules, stop and ask me. Don't pick for me.
