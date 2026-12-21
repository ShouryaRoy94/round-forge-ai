# Round Forge AI implementation guide

This guide maps the implemented production workflow to source folders and runtime behavior. For deployed infrastructure, see the [Render and Supabase deployment guide](render-supabase-deployment.md); for endpoint payloads, see the [API contract](api-contract.md). Local-only setup is documented separately in [development](development.md).

## Source map

| Location | Responsibility |
|---|---|
| `frontend/src/app/features/sign-in/` | Email/password registration and login |
| `frontend/src/app/features/dashboard/` | Session history, KPIs, and score trend |
| `frontend/src/app/features/interview-setup/` | Resume/JD intake, preferences, and editable context review |
| `frontend/src/app/features/live-interview/` | Transcript, SSE streaming, hints, skip, pause, and scratchpad |
| `frontend/src/app/features/report-card/` | Evaluation report, checklist, and export |
| `frontend/src/app/core/` | Auth state, API client, guards, interceptors, and feedback UI |
| `backend/src/main/java/com/prepguard/auth/` | Registration, login, BCrypt, and JWT issuance |
| `backend/src/main/java/com/prepguard/interview/api/` | REST, SSE, report, and export endpoints |
| `backend/src/main/java/com/prepguard/interview/application/` | Interview workflow, persistence orchestration, and async evaluator |
| `backend/src/main/java/com/prepguard/interview/agent/` | Typed Spring AI intake, blueprint, interviewer, and evaluation agents |
| `backend/src/main/java/com/prepguard/interview/domain/` | Records, enums, and interview state contracts |
| `backend/src/main/java/com/prepguard/interview/persistence/` | JPA entities and repositories |
| `backend/src/main/java/com/prepguard/mcp/` | MCP contracts, tool provider, and bounded tool implementations |
| `backend/src/main/resources/db/migration/` | PostgreSQL schema migrations |

## Candidate workflow

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->
```mermaid
flowchart TD
    wCandidate["Candidate"]
    wSetup["Setup wizard"]
    wIntakeApi["Intake API"]
    wPdf["PDFBox extraction when needed"]
    wIntake["Intake agent"]
    wReview["Editable context review"]
    wBlueprint["Blueprint agent"]
    wLive["Live interview room"]
    wDecision["Adaptive interviewer"]
    wStream["SSE response"]
    wEvaluate["Async evaluator"]
    wReport["Report card"]

    wCandidate -->|"adds resume and job description"| wSetup
    wSetup -->|"submits text or PDF"| wIntakeApi
    wIntakeApi -->|"PDF input"| wPdf
    wPdf -->|"resume text"| wIntake
    wIntakeApi -->|"text input"| wIntake
    wIntake -->|"typed candidate context"| wReview
    wReview -->|"saves reviewed context"| wBlueprint
    wBlueprint -->|"ordered topics and rubric"| wLive
    wLive -->|"answer and optional notes"| wDecision
    wDecision -->|"interviewer tokens"| wStream
    wStream -->|"renders response"| wLive
    wLive -->|"candidate ends or completes interview"| wEvaluate
    wEvaluate -->|"persisted rubric report"| wReport
```

## Persisted session lifecycle

Session status is stored in `interview_sessions`; tracker details are stored separately as JSONB. The database enum includes `ABANDONED`, but no public API currently transitions a session to that status.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->
```mermaid
flowchart TD
    sDraft["DRAFT"]
    sParsed["INTAKE_PARSED"]
    sBlueprint["BLUEPRINT_READY"]
    sProgress["IN_PROGRESS"]
    sEvaluating["EVALUATING"]
    sCompleted["COMPLETED"]
    sFailed["FAILED"]

    sDraft -->|"resume and job description parsed"| sParsed
    sDraft -->|"intake failure"| sFailed
    sParsed -->|"blueprint persisted"| sBlueprint
    sBlueprint -->|"interview started"| sProgress
    sProgress -->|"ended or all topics completed"| sEvaluating
    sEvaluating -->|"report persisted"| sCompleted
    sEvaluating -->|"evaluation failure"| sFailed
```

## Implementation notes

### Intake and blueprint

- The API accepts pasted resume text or a PDF up to 8 MB. Resume text is capped at 50,000 characters and the job description at 30,000.
- PDF files are converted to text by `ResumeTextExtractor`; the intake agent returns a typed `CandidateContext`.
- Resume and job-description values are treated as untrusted prompt data and XML-escaped before insertion into tagged prompt sections.
- Candidates can edit skills, experience, projects, skill gaps, and resume probes before saving context.
- Blueprint output is validated, topic indexes are normalized to zero-based order, and topic question counts must match the requested budget.

### Live interview

- Starting a blueprint-ready session creates the opening interviewer turn. Turns are persisted in order in `interview_turns`.
- The interviewer agent returns a typed decision for follow-up or topic progression. The separate response stream is delivered as SSE; the frontend uses `fetch()` and a readable stream to render tokens.
- Hints, skips, pause/resume, code notes, elapsed time, and topic progression update persisted session state. The hard limit is 60 turns; per-user create, message, and hint limits are currently process-local.
- The scratchpad performs bounded text heuristics. Candidate code is not executed.

### Evaluation and report

- Ending a session or reaching the last blueprint topic changes the status to `EVALUATING`.
- `InterviewEvaluator` runs with Spring `@Async`, loads the persisted transcript, and asks the evaluation agent for a typed rubric-backed report.
- The report and checklist are stored in PostgreSQL. The report endpoint returns `202 Accepted` while evaluation is in progress; the frontend polls until a report or failure is available.
- This executor is in-process, not a durable queue. A process restart can interrupt evaluation; use a persistent job system for deployments that need restart-safe work.

### Security and cross-cutting behavior

- Registration and login are public endpoints. Passwords are stored as BCrypt hashes; protected interview endpoints require a signed JWT and query session data by both session ID and authenticated user ID.
- The Angular HTTP interceptors attach JWT and correlation headers. API errors are routed to the shared toast UI; auth errors are shown in the sign-in modal.
- The backend returns RFC 7807 problem details, assigns a correlation ID, and records LLM phase, model label, latency, and outcome in `llm_audit_logs`.
- Keep model keys, database credentials, and JWT signing secrets in Render's environment settings or another secret manager, never in source control or frontend assets. `API_BASE_URL` is a public API origin, not a secret.

## Build and test checks

Run the backend tests and frontend production build before deploying. The frontend Docker build uses the Node version required by Angular:

```powershell
Set-Location backend
.\gradlew.bat test
Set-Location ..
docker build -f frontend\Dockerfile frontend
```

For local development, `docker compose up --build -d` starts the API and frontend using the configured Supabase database. To use the optional local PostgreSQL container, start it with `docker compose --profile local-db up -d postgres`, configure the datasource for the `postgres` Compose hostname, then run `docker compose up --build -d backend frontend`. Flyway applies schema migrations when the backend connects. This local stack is not the production deployment.

## Extending the implementation

1. Define or update a Java record in `interview/domain/` and validate external request records with Bean Validation.
2. Add workflow behavior in `interview/application/`; keep ownership checks on every user-scoped operation.
3. Add model interactions in the appropriate agent service, validate structured output, and persist success or failure audit records.
4. Add or update controller endpoints and the Angular API service and feature component together.
5. Add a Flyway migration for schema changes; do not rely on Hibernate schema generation.
6. Update the API contract and this guide, then run backend tests and the Angular production build.
