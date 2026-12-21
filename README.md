<div align="center">

# Round Forge AI

### Practice with purpose. Prepare for the interview that matters.

An adaptive mock-interview platform that turns your experience and a job description into a structured, interactive practice session with actionable feedback.

[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Angular](https://img.shields.io/badge/Angular-22-DD0031?style=for-the-badge&logo=angular&logoColor=white)](https://angular.dev/)
[![AI](https://img.shields.io/badge/AI-Google%20Gemini-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white)](https://ai.google.dev/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Render](https://img.shields.io/badge/Hosted%20on-Render-46E3B7?style=for-the-badge&logo=render&logoColor=white)](https://render.com/)
[![Supabase](https://img.shields.io/badge/Database-Supabase-3FCF8E?style=for-the-badge&logo=supabase&logoColor=white)](https://supabase.com/)

[🚀 Open the app](https://round-forge-web.onrender.com) · [🩺 API health](https://round-forge-api.onrender.com/actuator/health) · [📚 Deployment guide](docs/render-supabase-deployment.md)

</div>

## ▶️ Watch the walkthrough

Click the thumbnail to play the YouTube demo:

[![Round Forge AI walkthrough demo](https://img.youtube.com/vi/VXji08ypm7c/hqdefault.jpg)](https://www.youtube.com/watch?v=VXji08ypm7c)

---

## ✨ Your interview practice, end to end

Bring a resume and a target role. Round Forge AI creates an interview plan, conducts an adaptive interview, and saves a rubric-based report you can use to guide your next round of preparation.

| 🧭 Personalised setup | 🎙️ Adaptive practice | 📊 Useful feedback |
|---|---|---|
| Share resume text or a PDF and a job description. Review the extracted candidate context before the interview is generated. | Practise technical, behavioral, system-design, project-deep-dive, or mixed interviews. Answer in a live room with streaming interviewer responses. | Review an overall score, dimension scores, question-level notes, recurring gaps, and a study checklist. Export reports as Markdown or PDF. |

## 🏗️ Production architecture

The frontend and REST API have separate public HTTPS URLs. The browser calls the API directly; the API owns authentication, interview logic, persistence, and server-side model calls.

```mermaid
flowchart LR
    browser["Candidate browser"]
    web["Angular web app<br/>Render"]
    api["Spring Boot API<br/>REST and SSE"]
    db[("Supabase PostgreSQL")]
    model["Google Gemini API"]

    browser -->|"HTTPS page"| web
    browser -->|"HTTPS API_BASE_URL"| api
    api -->|"TLS and Flyway"| db
    api -->|"Backend model calls"| model

    classDef client fill:#e0f2fe,stroke:#0284c7,color:#0c4a6e,stroke-width:2px
    classDef service fill:#ede9fe,stroke:#7c3aed,color:#3b0764,stroke-width:2px
    classDef storage fill:#dcfce7,stroke:#16a34a,color:#14532d,stroke-width:2px
    classDef external fill:#fef3c7,stroke:#d97706,color:#78350f,stroke-width:2px
    class browser client
    class web,api service
    class db storage
    class model external
```

### 🔄 A session that moves you forward

```mermaid
flowchart LR
    candidate["Candidate"]
    intake["Resume and<br/>job description"]
    context["Review candidate<br/>context"]
    plan["Interview<br/>blueprint"]
    practice["Adaptive live<br/>interview"]
    evaluate["Rubric-based<br/>evaluation"]
    report["Report and<br/>study checklist"]

    candidate --> intake --> context --> plan --> practice --> evaluate --> report

    classDef start fill:#dbeafe,stroke:#2563eb,color:#172554,stroke-width:2px
    classDef prepare fill:#ede9fe,stroke:#7c3aed,color:#3b0764,stroke-width:2px
    classDef interview fill:#ffedd5,stroke:#ea580c,color:#7c2d12,stroke-width:2px
    classDef outcome fill:#dcfce7,stroke:#16a34a,color:#14532d,stroke-width:2px
    class candidate,intake start
    class context,plan prepare
    class practice interview
    class evaluate,report outcome
```

## 🌟 Highlights

- **Practice tailored to a role:** generate interview topics from the job description and candidate background.
- **Multiple interview styles:** technical, system design, behavioral, project deep dive, and mixed formats.
- **Live interaction:** streaming responses, hints, skip/pause controls, and a bounded code-and-architecture scratchpad.
- **Saved progress:** interview sessions, turns, reports, and study checklist state persist in PostgreSQL.
- **Secure-by-default foundations:** BCrypt password hashing, signed JWT authentication, ownership-scoped session access, and Flyway-managed database changes.
- **Production service separation:** Angular and Spring Boot deploy independently; the API URL is supplied to the frontend at container startup through `API_BASE_URL`.

## 🌐 Live services

| Service | URL | Purpose |
|---|---|---|
| Web application | [round-forge-web.onrender.com](https://round-forge-web.onrender.com) | Angular user interface |
| REST API | [round-forge-api.onrender.com](https://round-forge-api.onrender.com) | Authenticated interview endpoints, SSE, and health |
| Database | Supabase PostgreSQL | Private PostgreSQL persistence; accessed by the API only |

If you configure custom Render domains, use the actual service URLs in the Render environment settings. `API_BASE_URL` must be the API's HTTPS origin. `PREPGUARD_CORS_ALLOWED_ORIGINS` must exactly match the frontend's HTTPS origin.

## 🚀 Deploy and operate

1. Connect the repository to Render using the root [`render`](render.yaml) blueprint.
2. Set the Supabase Session pooler JDBC URL (port `5432`, `sslmode=require`), database username/password, JWT signing key, and Gemini API key on the API service.
3. Set `PREPGUARD_CORS_ALLOWED_ORIGINS` on the API and `API_BASE_URL` on the frontend to their respective public HTTPS origins.
4. Deploy and confirm the API health check and Flyway migrations complete.
5. Verify `flyway_schema_history` and the application tables in Supabase, then exercise registration, interview streaming, and report persistence.

Flyway creates and versions the application tables when the API starts. **Do not create the tables manually in Supabase's SQL Editor.** Follow the full [Render and Supabase deployment guide](docs/render-supabase-deployment.md) for environment variables, verification SQL, troubleshooting, and custom domains.

## 🛡️ Production readiness and data handling

The deployment configuration is production-oriented, but some application capabilities still need work before sensitive candidate data or higher scale:

- JWTs are currently stored in browser `sessionStorage`, where an XSS issue could expose them. A reviewed HttpOnly-cookie and CSRF design is a future hardening item.
- Email verification and password reset are not implemented.
- Rate limiting is process-local; evaluation runs in-process and can be interrupted by a restart. Keep one API instance until shared rate limiting and durable jobs are in place.
- Configure and test Supabase backup/restore, monitoring, alerts, and incident ownership.
- Review the LLM provider's privacy, retention, and regional terms before sending real resumes or job descriptions.

Keep database credentials, signing keys, and provider API keys in Render's environment settings or a secret manager. Never commit them or place them in frontend configuration. The frontend's `API_BASE_URL` is public and is not a secret.

## 🧰 Technology

| Layer | Technologies |
|---|---|
| Frontend | Angular standalone app, TypeScript, RxJS |
| API | Java 21, Spring Boot 3.5, Spring Security, Spring AI |
| Persistence | Supabase PostgreSQL, Spring Data JPA, Flyway, JSONB |
| AI | Google Gemini Developer API |
| Hosting | Render Docker web services |
| API style | REST, Server-Sent Events, RFC 7807 problem details |

## 📁 Repository map

```text
backend/       Spring Boot API, domain, persistence, Flyway migrations
frontend/      Angular application and production Nginx container
docs/          Deployment, architecture, API contract, implementation, local setup
render.yaml    Render services Blueprint
docker-compose.yml
```

## 📖 Documentation

- [Production deployment to Render and Supabase](docs/render-supabase-deployment.md)
- [Production architecture](docs/architecture.md)
- [REST and SSE API contract](docs/api-contract.md)
- [Implementation guide](docs/implementation.md)
- [Architecture diagrams](.github/modernize/assessment/engines/facts/architecture-diagram.md)
- [Optional local development and troubleshooting](docs/development.md)

<details>
<summary>🏠 Local development</summary>

Local development uses Docker Compose or the Angular dev server. Localhost URLs and development credentials are for local use only; they are not production service endpoints. See [development](docs/development.md).

</details>

## ⚖️ License

This project is distributed under the [MIT License](LICENSE).
