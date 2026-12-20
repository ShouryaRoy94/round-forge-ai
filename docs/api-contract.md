# Production API contract

The deployed REST API is available at the public HTTPS URL shown by the Render `round-forge-api` service. Endpoint paths below are relative to that origin. The Angular frontend uses its runtime `API_BASE_URL` setting to call the API directly. Configure the API's `PREPGUARD_CORS_ALLOWED_ORIGINS` to the exact public frontend origin; never use a localhost origin in production.

`POST /api/auth/register` and `POST /api/auth/login` are public. Every other `/api/**` route requires a Round Forge JWT. The API scopes session endpoints to the authenticated user's UUID. JSON errors use RFC 7807.

| Method | Path | Behavior |
|---|---|---|
| `POST` | `/api/auth/register` | Body `{ "email": "...", "password": "...", "fullName": "..." }`; password must be at least 12 characters and no more than 72 UTF-8 bytes. Creates a BCrypt hash and returns a one-hour signed access token. |
| `POST` | `/api/auth/login` | Body `{ "email": "...", "password": "..." }`; returns the same token response. Invalid credentials return `401` without distinguishing unknown email from wrong password. |
| `POST` | `/api/interviews/intake` | JSON intake with raw resume text, JD, mode, difficulty, persona, duration, and question budget preference; parses context. |
| `POST` | `/api/interviews/intake/pdf` | Multipart intake using `request` JSON plus `resumeFile` PDF (8 MB max). |
| `GET` | `/api/interviews` | List the caller's sessions, newest first. |
| `GET` | `/api/interviews/{id}` | Fetch an owned session, context, blueprint, and tracker. |
| `PUT` | `/api/interviews/{id}/context` | Save reviewed candidate context while in `INTAKE_PARSED`. |
| `POST` | `/api/interviews/{id}/blueprint` | Generate a blueprint from `{ "questionBudget": 5 }`. |
| `POST` | `/api/interviews/{id}/start` | Start a `BLUEPRINT_READY` session and return the opening turn. |
| `GET` | `/api/interviews/{id}/turns?afterTurnIndex=-1` | Recover persisted turns after a cursor. |
| `POST` | `/api/interviews/{id}/turns/stream` | Submit `{ "answer": "...", "codeOrNotes": "..." }`; SSE events carry `StreamEvent` objects. |
| `POST` | `/api/interviews/{id}/hint` | Generate and persist a hint. |
| `POST` | `/api/interviews/{id}/skip` | Record a skipped question and advance the configured question/topic. |
| `POST` | `/api/interviews/{id}/pause` | Persist paused timer state. |
| `POST` | `/api/interviews/{id}/resume` | Resume a paused timer. |
| `POST` | `/api/interviews/{id}/end` | End and enqueue in-process asynchronous evaluation. |
| `POST` | `/api/interviews/{id}/scratchpad/evaluate` | Bounded heuristic code/edge-case inspection; submitted code is not executed. |
| `GET` | `/api/interviews/{id}/report` | Returns report and status; `202` while evaluation is running. |
| `PATCH` | `/api/interviews/{id}/report/checklist/{itemId}` | Body `{ "completed": true }`; persists checklist state. |
| `GET` | `/api/interviews/{id}/report/export?format=markdown\|pdf` | Download report. |

SSE names are `token`, `done`, and `error`; payloads are JSON `StreamEvent` records (`type`, `content`, optional `turnIndex`). After reconnecting, fetch turns before submitting another answer.

The dashboard aggregate is not a separate endpoint; the frontend derives its summary from the caller's session list and completed reports.
