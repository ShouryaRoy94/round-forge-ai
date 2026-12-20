# Round Forge AI

Round Forge AI is an adaptive mock-interview platform built as a Gradle/Spring Boot backend and an Angular standalone frontend. It guides a candidate through intake, blueprint creation, a persisted live interview, and rubric-backed evaluation. Users register with email and a password; the backend stores BCrypt password hashes in PostgreSQL and issues signed JWTs.

## System at a glance

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    rBrowser["Candidate browser"]
    rAngular["Angular frontend"]
    rApi["Spring Boot API"]
    rPostgres[("PostgreSQL 16")]
    rGemini["Google Gemini API"]

    rBrowser -->|"uses"| rAngular
    rAngular -->|"REST and SSE"| rApi
    rApi -->|"persists sessions and reports"| rPostgres
    rApi -->|"backend model calls"| rGemini
```

## Interview workflow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    rCandidate["Candidate"]
    rIntake["1. Resume and job description"]
    rReview["2. Review extracted context"]
    rBlueprint["3. Build topic blueprint"]
    rLive["4. Adaptive live interview"]
    rEvaluation["5. Async rubric evaluation"]
    rReport["Report and study checklist"]
    rSessionData[("Persisted interview data")]

    rCandidate -->|"provides context"| rIntake
    rIntake -->|"typed candidate profile"| rReview
    rReview -->|"approved context"| rBlueprint
    rBlueprint -->|"topics and rubrics"| rLive
    rLive -->|"transcript"| rEvaluation
    rEvaluation -->|"scores and feedback"| rReport
    rIntake -->|"saves"| rSessionData
    rBlueprint -->|"saves"| rSessionData
    rLive -->|"saves turns and state"| rSessionData
    rEvaluation -->|"saves report"| rSessionData
```

## Repository layout

```text
backend/       Spring Boot 3, Java 21, Gradle, Spring AI, PostgreSQL
frontend/      Angular standalone application
docs/          Architecture, API contract, and local development notes
docker-compose.yml
```

## Free local development

Recommended for a no-cost prototype: Neon Free for PostgreSQL and Gemini Developer API Free for model calls. The backend Gradle wrapper is included.

1. Follow the [step-by-step local setup guide](docs/development.md).
2. Register at `http://localhost:4200`.

**Free-tier privacy warning:** Google may use unpaid Gemini prompts/responses to improve products and may send them for human review; Google says not to submit personal or sensitive information. Use fabricated resumes/JDs only with the free Gemini tier. For real resumes, use a local model or a provider plan whose data terms meet your needs.

Docker Compose can alternatively run PostgreSQL locally. See [local setup and provider options](docs/development.md).

More detail:
- [Architecture and implementation notes](docs/architecture.md)
- [Architecture diagrams](.github/modernize/assessment/engines/facts/architecture-diagram.md)
- [Implementation guide](docs/implementation.md)
- [REST and SSE API contract](docs/api-contract.md)
- [Local setup, Neon, Gemini, and troubleshooting](docs/development.md)
- [Production deployment to Render and Neon](docs/render-neon-deployment.md)

## Current status

The repository includes Render container deployment configuration, Neon-compatible PostgreSQL connectivity, and Flyway-managed schema creation. Before handling real candidate data or scaling out, review the security and operational limitations in the [production deployment guide](docs/render-neon-deployment.md), including email verification/password reset, browser token storage, shared rate limiting, and durable evaluation jobs.
