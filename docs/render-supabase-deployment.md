# Production deployment on Render and Supabase

This guide deploys the Angular frontend and Spring Boot REST API as separate public Render services and uses Supabase PostgreSQL. Each Render service has its own HTTPS URL. The browser calls the API's public HTTPS URL directly, and the API accepts browser requests only from the configured frontend origin. Flyway applies database migrations automatically when the API starts.

## Before you deploy

- Push this repository to a GitHub repository accessible to Render.
- The Render Blueprint is in Singapore. Choose the closest available Supabase region to the API; Singapore is a good match for the current deployment, while Mumbai may suit services and users located in India. Keep the database and API in nearby regions to reduce latency.
- Have a Gemini API key ready. The key stays in the backend environment, never in the frontend.
- Generate a new signing key for production. Do not reuse your local or development key:

  ```powershell
  $bytes = New-Object byte[] 32
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  $rng.GetBytes($bytes)
  [Convert]::ToBase64String($bytes)
  ```

- The included Render blueprint selects paid `0.5c-512mb` instances. Confirm current [Render pricing](https://render.com/pricing) and [Supabase pricing](https://supabase.com/pricing); configure backup/retention appropriate to your data.

## 1. Create the Supabase database

1. In the [Supabase Dashboard](https://supabase.com/dashboard), create a project in the region nearest the Render API. Save the database password securely.
2. Open **Project Settings → Database → Connect** and select **Session pooler**. Copy its hostname, port (`5432`), database (`postgres`), and username (typically `postgres.<project-ref>`). Use the exact values provided for your project.
3. Use Session pooler, not Transaction pooler (normally port `6543`). A persistent session supports Flyway DDL and advisory locks and avoids transaction-pooler limitations.
4. Configure these three environment variables on the Render API service:

   - `SPRING_DATASOURCE_URL`: `jdbc:postgresql://YOUR-SESSION-POOLER-HOST:5432/postgres?sslmode=require`
   - `SPRING_DATASOURCE_USERNAME`: the Session pooler username, usually `postgres.YOUR_PROJECT_REF`
   - `SPRING_DATASOURCE_PASSWORD`: the Supabase database password

   Replace the uppercase placeholders; do not include angle brackets. Use the JDBC URL format shown and keep the password in its separate variable, not embedded in the URL. Keep all credentials in Render's environment settings, not in this repository. Do not add a `channel_binding` query parameter copied from a libpq connection string.

The API's Hikari pool is capped at five connections per instance and keeps no minimum idle connections to limit persistent Supabase sessions. Keep the API at one instance unless you account for the total connection budget across all instances.

### Creating and checking the tables

Do **not** create the application tables manually in Supabase's SQL Editor. On the first successful API startup against a clean `public` schema, Flyway runs `V1__initial_schema.sql` and `V2__local_password_auth.sql`; Hibernate then validates the resulting schema. The application tables and indexes are created and applied versions are recorded in `public.flyway_schema_history`. Later schema changes should be added as new Flyway migrations.

After the backend has started, run these read-only verification queries in the Supabase **SQL Editor**:

```sql
SELECT version, description, success
FROM public.flyway_schema_history
ORDER BY installed_rank;
```

```sql
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_type = 'BASE TABLE'
ORDER BY table_name;
```

The application tables are `evaluation_reports`, `interview_sessions`, `interview_turns`, `llm_audit_logs`, and `users`; `flyway_schema_history` is maintained by Flyway. Confirm both Flyway versions succeeded and the five application tables are present. If not, check the API service logs for a database connection or migration error before retrying.

This repository configures the new database and migrations; it does not copy existing Neon data. If existing user/session/report data must be retained, plan and verify a separate export/import before switching production traffic. Do not restore an old schema over a clean target without preserving and validating its Flyway history.

## 2. Deploy with the Render Blueprint

1. In the [Render Dashboard](https://dashboard.render.com/), choose **New → Blueprint** and connect this repository.
2. Render reads [`render.yaml`](../render.yaml) and creates two public web services:
   - `round-forge-api`: Spring Boot REST API, health-checked at `/actuator/health`.
   - `round-forge-web`: Angular/Nginx frontend, health-checked at `/`.
3. In the API service's environment settings, provide the three Supabase variables above, `PREPGUARD_JWT_SECRET_BASE64` (the generated Base64 value), and `GEMINI_API_KEY`.
4. Set `PREPGUARD_CORS_ALLOWED_ORIGINS` on the API service to the frontend's exact HTTPS origin, for example `https://round-forge-web.onrender.com` (no trailing slash). If Render assigned a different public hostname, use that exact hostname instead.
5. Set `API_BASE_URL` on the frontend service to the API's public HTTPS origin, for example `https://round-forge-api.onrender.com` (no trailing slash). Use the actual URL displayed in the Render dashboard.
6. Confirm both services use the same Render region. The browser calls the API directly; the frontend container only serves the Angular app and receives `API_BASE_URL` at startup through `40-runtime-config.sh`.
7. Deploy. Verify both health checks pass and the API logs show Flyway completed successfully. Open the frontend's public URL and register a test account.
8. For custom domains, set the API's CORS origin to the exact frontend domain and the frontend's `API_BASE_URL` to the API domain, both with `https://`.

Render assigns each service its own HTTPS URL. The production `API_BASE_URL` must be that public API origin, not `localhost` or a private Render hostname. For local Docker Compose only, the frontend uses `http://localhost:8080` to call the locally published backend port. The Angular development server continues to use its local `/api` proxy.

## 3. Verify the deployment

- Load the public frontend over HTTPS and register/login.
- Confirm authenticated API calls work from the frontend and that the browser's network panel shows requests going to the API's public HTTPS URL. Confirm the API's own public URL responds at `/actuator/health`.
- Confirm both successful Flyway versions and the five application tables exist in Supabase using the queries above.
- Start an interview with synthetic data, exercise SSE streaming, and verify the completed report persists after an API restart.
- Review Render and Supabase logs, usage, backup/restore settings, and billing alerts.

## Manual steps after merging

1. Create/select the Supabase project and region; the Render Blueprint cannot provision or select your Supabase database.
2. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` on the Render API service using the Session pooler values, then deploy/redeploy the API.
3. If previous Neon credentials were exposed, rotate/revoke them in Neon. If Supabase credentials have been exposed, rotate the Supabase database password and update Render. Rotate any exposed JWT signing or Gemini API keys at their provider as well. Never put new values in `.env.example`, source control, or frontend settings.
4. If migrating existing data, export/import and verify it separately before directing users to the new database; this code change does not transfer Neon records.
5. Verify the API health check, Flyway history, public tables, registration/login, and a persisted test report. The frontend runtime URL and Render CORS settings remain the existing public service URLs unless those URLs changed.

## Production limitations to resolve before real candidate data or scaling

The infrastructure can run on Render and Supabase, but a successful deployment does not by itself make the application suitable for every production use:

- Authentication currently uses a one-hour JWT in browser `sessionStorage`; an XSS issue could expose it. Use a reviewed secure `HttpOnly` cookie design with CSRF protection before relying on it for sensitive accounts.
- Email verification and password reset are not implemented.
- Rate limiting and evaluation jobs are process-local/in-process. Keep the API at one instance; scaling or restarting it can reset limits or interrupt an evaluation. Use shared rate limiting and a durable job queue before horizontal scaling or requiring restart-safe reports.
- Configure Supabase backup/retention and test restore procedures. Confirm privacy, retention, and regional terms for the LLM provider; do not send real candidate resumes to a provider plan whose terms do not meet your requirements.
- Set up alerts, logs, incident response, and an operational owner. Review privacy obligations and obtain appropriate user consent for resume and interview data processing.

For local development and Docker Compose, see [development](development.md).
