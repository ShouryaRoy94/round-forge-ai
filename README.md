# Round Forge AI

Round Forge AI is an adaptive mock-interview application deployed as an Angular frontend and a Spring Boot REST API, backed by Neon PostgreSQL. It guides candidates through resume/job intake, interview blueprint creation, a persisted live interview, and rubric-based evaluation. Accounts use email/password authentication; the API stores BCrypt password hashes and issues signed JWTs.

## Production deployment

The production topology uses separate public HTTPS services:

| Component | Production endpoint |
|---|---|
| Angular web application | [round-forge-web.onrender.com](https://round-forge-web.onrender.com) |
| REST and SSE API | [round-forge-api.onrender.com](https://round-forge-api.onrender.com) |
| PostgreSQL | Neon production branch; never exposed to the browser |
| LLM provider | Google Gemini API, called only by the backend |

The browser reads the frontend runtime setting `API_BASE_URL` and calls the API's HTTPS URL directly. The API's `PREPGUARD_CORS_ALLOWED_ORIGINS` must match the frontend's exact HTTPS origin. Flyway applies the database schema migrations when the API starts; do not create or alter application tables manually in Neon.

To provision or redeploy the services, configure secrets, verify database migrations, and test the live application, follow the [Render and Neon deployment guide](docs/render-neon-deployment.md). The root [`render.yaml`](render.yaml) defines both Render web services. Keep database credentials, the JWT signing key, and the Gemini API key in Render's environment settings—not in Git or frontend configuration.

## Production readiness

The current deployment is operational infrastructure, not a claim that every security and reliability requirement for sensitive or large-scale use is complete. Before using real candidate data or increasing traffic, review the [production limitations](docs/render-neon-deployment.md#production-limitations-to-resolve-before-real-candidate-data-or-scaling), especially:

- JWTs are currently stored in browser `sessionStorage`; an XSS issue could expose them.
- Email verification and password reset are not implemented.
- Rate limiting is process-local, and interview evaluation runs in-process rather than in a durable queue.
- Database backups/retention, restore drills, monitoring, and provider privacy terms must be configured and reviewed for the intended use.

Do not submit sensitive candidate data to an LLM plan unless its privacy, retention, and regional terms have been reviewed and accepted.

## System at a glance

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    rBrowser["Candidate browser"]
    rAngular["Angular frontend"]
    rApi["Spring Boot API"]
    rPostgres[("Neon PostgreSQL")]
    rGemini["Google Gemini API"]

    rBrowser -->|"uses"| rAngular
    rAngular -->|"HTTPS REST and SSE via API_BASE_URL"| rApi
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
docs/          Production deployment, architecture, API contract, and local setup
docker-compose.yml
render.yaml
```

## Documentation

- [Production deployment to Render and Neon](docs/render-neon-deployment.md)
- [Architecture and implementation notes](docs/architecture.md)
- [Architecture diagrams](.github/modernize/assessment/engines/facts/architecture-diagram.md)
- [Implementation guide](docs/implementation.md)
- [REST and SSE API contract](docs/api-contract.md)
- [Optional local development and troubleshooting](docs/development.md)

Local development uses Docker Compose or the Angular dev server; localhost URLs and development credentials are for local use only. They are not production service endpoints. See [development.md](docs/development.md).
