# Round Forge AI

Round Forge AI is an adaptive mock-interview platform built as a Gradle/Spring Boot backend and an Angular standalone frontend. It guides a candidate through intake, blueprint creation, a persisted live interview, and rubric-backed evaluation. Users register with email and a password; the backend stores BCrypt password hashes in PostgreSQL and issues signed JWTs.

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

## Current status

The application has local email/password authentication, typed interview contracts, Flyway migrations, backend endpoints, frontend feature routes, and development infrastructure. Email verification/password reset and production-grade token storage, rate limiting, and durable evaluation jobs still need to be added before production deployment.
