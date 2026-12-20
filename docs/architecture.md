# Round Forge AI architecture

See the [detailed architecture diagram](../.github/modernize/assessment/engines/facts/architecture-diagram.md) for the application layers and component relationships, and the [implementation guide](implementation.md) for source locations and workflow details.

## Deployment view

Locally, Compose runs the Angular site, Spring Boot API, and PostgreSQL. In the Render deployment, the public Angular/Nginx service proxies REST and SSE requests to a private Spring Boot service, which connects to Neon PostgreSQL. Gemini is called only by the backend.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    dBrowser["Candidate browser"]
    subgraph dLocal["Local Docker Compose"]
        dWeb["Angular frontend"]
        dApi["Spring Boot API"]
        dDb[("PostgreSQL 16")]
    end
    subgraph dProduction["Render and Neon"]
        dRenderWeb["Public Angular and Nginx"]
        dRenderApi["Private Spring Boot API"]
        dNeon[("Neon PostgreSQL")]
    end
    dGemini["Google Gemini API"]

    dBrowser -->|"web interface"| dWeb
    dWeb -->|"REST and SSE requests"| dApi
    dApi -->|"JPA and Flyway"| dDb
    dBrowser -->|"web interface"| dRenderWeb
    dRenderWeb -->|"REST and SSE requests"| dRenderApi
    dRenderApi -->|"TLS, JPA, and Flyway"| dNeon
    dApi -->|"Spring AI model calls"| dGemini
    dRenderApi -->|"Spring AI model calls"| dGemini
```

## Persistence relationships

The schema keeps users, sessions, and turns relational while storing flexible context, blueprint, tracker, and report details as JSONB. LLM audit records can be retained without a session reference after session deletion.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    pUsers["users"]
    pSessions["interview_sessions"]
    pTurns["interview_turns"]
    pReports["evaluation_reports"]
    pAudit["llm_audit_logs"]

    pUsers -->|"owns many"| pSessions
    pSessions -->|"contains ordered turns"| pTurns
    pSessions -->|"has one report"| pReports
    pSessions -.->|"optional audit reference"| pAudit
```

## Runtime shape

- `backend/` is a Java 21 / Spring Boot 3.5 service built with Gradle. Spring Data JPA and Flyway persist interview state and reports in PostgreSQL JSONB columns. Spring AI uses the Gemini Developer API by default.
- `frontend/` is an Angular standalone app with feature routes, signal-based state, functional interceptors, and native `fetch` streaming for SSE.
- `docker-compose.yml` runs the web app, API, and pgvector-enabled PostgreSQL image. The schema does not install or use the vector extension yet.

## Interview flow

1. Intake accepts plain resume text or a PDF, extracts text with PDFBox, and asks Spring AI for a typed `CandidateContext`.
2. The candidate can edit the context. Blueprint generation returns ordered topics and explicit rubric signals.
3. Live interview turns and state are stored in the database; a structured decision controls follow-up/topic progression, and interviewer content is streamed over SSE.
4. Ending the interview starts an asynchronous evaluator. The report is persisted and can be polled, checked off, or exported as Markdown/PDF.

LLM prompts wrap resume, job-description, candidate-answer, and transcript content in escaped XML tags and explicitly treat those values as untrusted. Input limits and a 40-second model timeout are configured. The current rate limiter is process-local; deploy behind a shared gateway or replace it with a distributed limiter before running multiple API replicas.

The Spring AI MCP server publishes tools for resume-context extraction, domain rubric lookup, bounded code-text inspection, and authenticated state actions. The code checker does not execute candidate-provided code.
The live room supports optional browser speech recognition for dictation and speech synthesis for interviewer responses; support depends on browser permissions and implementation.

## Accounts and isolation

Users register and log in with email/password through `/api/auth`. Passwords are hashed with BCrypt (work factor 12) before they are stored; plaintext passwords are never persisted. The API issues one-hour, HS256 signed JWTs using `PREPGUARD_JWT_SECRET_BASE64`. The key must be generated locally, contain at least 32 random bytes before Base64 encoding, and must never be committed. Every session lookup includes both session ID and authenticated owner ID. The frontend does not contain model credentials.

The browser stores the access token in session storage for the active tab. This is a local-development foundation; production should prefer secure HttpOnly cookies and CSRF protection, add email verification and password reset, and use a managed signing secret. Current rate limiting is process-local and should move to shared infrastructure before horizontal scaling.

## LLM and data use

The default provider is Google Gemini Developer API using `gemini-3.5-flash-lite`. Keep `GEMINI_API_KEY` on the backend. Gemini's current unpaid tier may use prompts and responses for product improvement and human review; don't send real resumes, secrets, or confidential JDs to that tier. Review current model access, rate limits, privacy terms, and regional restrictions before use.

## Data and observability

Flyway owns schema creation; Hibernate runs in `validate` mode. Candidate context, blueprint, state, and report details are JSONB. LLM call audit rows record phase, configured-model label, latency, success/failure, and bounded error details. Token counts are nullable until the chosen Spring AI provider exposes reliable usage metadata for all call modes.

Correlation IDs are accepted when syntactically valid or generated by the API, returned in `X-Correlation-ID`, and added to MDC. API exceptions use RFC 7807 `ProblemDetail`.

## Operational hardening still required

- Configure HTTPS, database TLS, managed secrets, email verification/password reset, and backup/retention policies. See the [Render and Neon deployment guide](render-neon-deployment.md).
- Keep the MCP endpoint behind authenticated network access; state mutation tools derive ownership from the verified JWT, never from tool-supplied user IDs.
- Move rate limiting to shared infrastructure for horizontal scaling.
- Add provider-specific token usage extraction and cost accounting.
- Add idempotency keys for answer submissions and durable queue-backed evaluation for deployments requiring restart-safe jobs.
- Review provider terms for the deployed audience/region and use a privacy-appropriate LLM plan for real candidate data.
- Run integration/load tests against the selected LLM provider and PostgreSQL deployment.
