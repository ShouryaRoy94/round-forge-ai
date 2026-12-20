# Architecture Diagram

Round Forge AI is a browser-based mock interview application with a stateless Spring Boot API, PostgreSQL persistence, and a backend-only Gemini integration. The diagrams show the runtime layers and the principal component dependencies.

## Application Architecture

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph ClientLayer["Client Layer"]
        Browser["Candidate browser"]
    end
    subgraph FrontendLayer["Frontend Layer"]
        Angular["Angular standalone app"]
    end
    subgraph BackendLayer["Backend Layer"]
        Api["Spring MVC API and SSE"]
        Jwt["JWT security"]
        Workflow["Interview workflow services"]
        Agents["Spring AI agents"]
        McpTools["MCP tools and contracts"]
        PdfParser["PDFBox resume parser"]
    end
    subgraph DataLayer["Data Layer"]
        Jpa["Spring Data JPA and Flyway"]
        Postgres[("PostgreSQL 16 JSONB")]
    end
    subgraph ModelLayer["External Model"]
        Gemini["Google Gemini API"]
    end

    Browser -->|"browser interactions"| Angular
    Angular -->|"REST and SSE requests"| Api
    Api -->|"authenticate and authorize"| Jwt
    Jwt -->|"authorized request"| Workflow
    Api -->|"extract PDF text"| PdfParser
    PdfParser -->|"resume text"| Workflow
    Workflow -->|"typed model prompts"| Agents
    Agents -->|"model requests"| Gemini
    Workflow -->|"bounded tool operations"| McpTools
    Workflow -->|"sessions turns and reports"| Jpa
    Agents -->|"LLM audit records"| Jpa
    Jpa -->|"SQL and JSONB"| Postgres
```

### Technology Stack Summary

| Layer | Technology | Version | Purpose |
|---|---|---|---|
| Frontend | Angular, TypeScript | Angular 22.3, TypeScript 6.0.3 | Standalone UI, signal state, API client, SSE rendering |
| Backend | Java, Spring Boot, Gradle | Java 21, Spring Boot 3.5.6, Gradle 8.14.3 | REST API, authentication, workflow orchestration |
| AI | Spring AI, Google Gemini | Spring AI 1.1.8, `gemini-3.5-flash-lite` default | Typed intake, blueprint, interviewer, and evaluation outputs |
| Persistence | PostgreSQL, Spring Data JPA, Flyway | PostgreSQL 16, Flyway-managed schema | Relational records and JSONB context, blueprint, state, and report |
| Resume parsing | Apache PDFBox | 3.0.5 | Extract text from uploaded PDF resumes |
| Local deployment | Docker Compose | Compose specification | Runs frontend, backend, and PostgreSQL locally |

### Data Storage & External Services

PostgreSQL stores users, sessions, ordered interview turns, evaluation reports, and LLM audit rows. Flexible candidate context, blueprint, state tracker, dimensions, feedback, and checklist data use JSONB. The Compose image includes the pgvector distribution, but the application does not create the vector extension or perform vector search. Google Gemini is the external model provider; its API key is configured only on the backend. No Redis or external queue is currently used.

### Key Architectural Decisions

- The browser calls a stateless JWT-secured API; ownership is enforced by querying each session with both its ID and authenticated user ID.
- Interview turns remain ordered relational rows while evolving agent outputs and state are JSONB.
- Interview evaluation is dispatched with in-process Spring `@Async`; it is not restart-durable.

## Component Relationships

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph cPresentation["Presentation"]
        cFeatures["Angular feature routes"]
        cApiClient["Interview API client"]
        cInterceptors["JWT and correlation interceptors"]
        cAuthController["AuthController"]
        cInterviewController["InterviewController"]
    end
    subgraph cApplication["Application"]
        cAuthService["AuthService"]
        cInterviewService["InterviewApplicationService"]
        cResumeParser["ResumeTextExtractor"]
        cEvaluator["InterviewEvaluator"]
        cEvalPersistence["EvaluationPersistenceService"]
        cExport["ReportExportService"]
    end
    subgraph cAgentLayer["Agents and tools"]
        cIntake["IntakeAgentService"]
        cBlueprint["BlueprintAgentService"]
        cInterviewer["InterviewerAgentService"]
        cEvaluation["EvaluationAgentService"]
        cMcpConfig["MCP tool configuration"]
        cMcpTools["PrepGuardMcpTools"]
    end
    subgraph cPersistence["Persistence"]
        cUserRepo["UserRepository"]
        cSessionRepo["InterviewSessionRepository"]
        cTurnRepo["InterviewTurnRepository"]
        cReportRepo["EvaluationReportRepository"]
        cAuditRepo["LlmAuditLogRepository"]
    end
    subgraph cCrossCutting["Cross cutting"]
        cSecurity["Security configuration"]
        cCorrelation["Correlation ID filter"]
        cCurrentUser["CurrentUser"]
        cRateLimiter["RequestRateLimiter"]
        cExceptionAdvice["API exception handler"]
    end

    cFeatures -->|"calls"| cApiClient
    cInterceptors -.->|"wraps requests"| cApiClient
    cApiClient -->|"HTTP and SSE"| cInterviewController
    cApiClient -->|"HTTP"| cAuthController
    cAuthController -->|"register and login"| cAuthService
    cAuthService -->|"reads and writes users"| cUserRepo
    cInterviewController -->|"coordinates interview"| cInterviewService
    cInterviewController -->|"extracts PDF text"| cResumeParser
    cInterviewController -->|"exports report"| cExport
    cInterviewService -->|"parses context"| cIntake
    cInterviewService -->|"builds blueprint"| cBlueprint
    cInterviewService -->|"scores and streams turns"| cInterviewer
    cInterviewService -->|"loads and saves"| cSessionRepo
    cInterviewService -->|"loads and saves"| cTurnRepo
    cInterviewService -->|"loads and saves"| cReportRepo
    cInterviewService -->|"dispatches evaluation"| cEvaluator
    cEvaluator -->|"loads session"| cSessionRepo
    cEvaluator -->|"loads turns"| cTurnRepo
    cEvaluator -->|"evaluates transcript"| cEvaluation
    cEvaluator -->|"persists result"| cEvalPersistence
    cEvalPersistence -->|"saves report"| cReportRepo
    cEvalPersistence -->|"updates session status"| cSessionRepo
    cIntake -->|"records model audit"| cAuditRepo
    cBlueprint -->|"records model audit"| cAuditRepo
    cInterviewer -->|"records model audit"| cAuditRepo
    cEvaluation -->|"records model audit"| cAuditRepo
    cMcpConfig -->|"publishes"| cMcpTools
    cMcpTools -->|"uses interview workflow"| cInterviewService
    cMcpTools -->|"uses intake agent"| cIntake
    cMcpTools -->|"resolves identity"| cCurrentUser
    cInterviewController -->|"resolves identity"| cCurrentUser
    cInterviewController -->|"checks limits"| cRateLimiter
    cMcpTools -->|"checks limits"| cRateLimiter
    cSecurity -.->|"protects endpoints"| cAuthController
    cSecurity -.->|"protects endpoints"| cInterviewController
    cCorrelation -.->|"adds request ID"| cAuthController
    cCorrelation -.->|"adds request ID"| cInterviewController
    cExceptionAdvice -.->|"formats errors"| cAuthController
    cExceptionAdvice -.->|"formats errors"| cInterviewController
```

### Component Inventory

| Component | Layer | Type | Responsibility |
|---|---|---|---|
| Angular feature routes | Presentation | Standalone components | Dashboard, setup, live interview, report, and sign-in screens |
| Interview API client | Presentation | Angular service | Typed HTTP calls and report export URLs |
| JWT and correlation interceptors | Cross cutting | Functional HTTP interceptors | Add auth/correlation headers and surface API errors |
| AuthController and AuthService | API and application | REST controller and service | Register users, verify passwords, and issue JWTs |
| InterviewController | API | REST controller | Enforce user scope and expose interview operations |
| InterviewApplicationService | Application | Service | Coordinate session, turn, state, report, and agent work |
| ResumeTextExtractor | Application | Service | Extract bounded text from PDF uploads |
| IntakeAgentService | AI | Service | Extract typed candidate context |
| BlueprintAgentService | AI | Service | Generate and validate ordered topics and rubrics |
| InterviewerAgentService | AI | Service | Decide follow-ups and stream interviewer responses |
| EvaluationAgentService | AI | Service | Generate the rubric-backed evaluation report |
| InterviewEvaluator | Application | Async service | Dispatch evaluation in-process and handle failures |
| EvaluationPersistenceService | Application | Service | Persist evaluation result and terminal status |
| PrepGuardMcpTools | MCP | Tool component | Expose bounded resume, rubric, code-text, and state tools |
| JPA repositories | Persistence | Spring Data repositories | Read and write user, session, turn, report, and audit data |
| Security configuration | Cross cutting | Spring Security configuration | Stateless JWT authentication and endpoint authorization |
| Correlation ID filter | Cross cutting | Servlet filter | Propagate request IDs through responses and MDC |
| RequestRateLimiter | Cross cutting | In-memory limiter | Bound creation, message, and hint request rates per process |
| API exception handler | Cross cutting | Controller advice | Return RFC 7807 problem details |
