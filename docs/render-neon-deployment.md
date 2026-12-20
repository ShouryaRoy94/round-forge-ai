# Production deployment on Render and Neon

This guide deploys the Angular frontend and Spring Boot REST API as separate public Render services and uses Neon for PostgreSQL. Each Render service has its own HTTPS URL. The browser calls the API's public HTTPS URL directly, and the API accepts browser requests only from the configured frontend origin. Flyway applies the database migrations automatically when the API starts.

## Before you deploy

- Push this repository to a GitHub repository accessible to Render.
- The Render Blueprint is set to Singapore to match the services shown in your Render screenshot. Keep the Neon project in Singapore or a nearby region where possible.
- Have a Gemini API key ready. The key stays in the backend environment, never in the frontend.
- Generate a new signing key for production. Do not reuse your local or development key:

  ```powershell
  $bytes = New-Object byte[] 32
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  $rng.GetBytes($bytes)
  [Convert]::ToBase64String($bytes)
  ```

- The included Render blueprint selects paid `0.5c-512mb` instances so the services do not use free-tier sleep behavior. Confirm current [Render pricing](https://render.com/pricing) and [Neon pricing](https://neon.com/pricing) before provisioning; choose a Neon plan with backups/retention appropriate to your data.

## 1. Create the Neon database

1. In the [Neon Console](https://console.neon.tech/), create a project and database. Save the database name, role/user, and generated password.
2. Open **Connect**, select the correct branch and database, and copy the connection details. Use the pooled endpoint (`-pooler` in the hostname) for the application.
3. Configure these three environment variables on the Render API service:

   - `SPRING_DATASOURCE_URL`: `jdbc:postgresql://YOUR-POOLER-HOST/YOUR_DATABASE?sslmode=require`
   - `SPRING_DATASOURCE_USERNAME`: the Neon role/user
   - `SPRING_DATASOURCE_PASSWORD`: the Neon role password

   Replace the uppercase placeholders; do not include angle brackets. The JDBC URL must start with `jdbc:postgresql://`. Keep the credentials in Render's environment settings, not in this repository. If a password is embedded in a URL instead of configured separately, URL-encode its special characters.

### Creating and checking the tables

Do **not** create the tables by pasting the migration SQL into Neon's SQL Editor. On the first successful API startup, Flyway runs `V1__initial_schema.sql` and `V2__local_password_auth.sql`; Hibernate then validates the resulting schema. This creates the tables and indexes and records applied versions in `flyway_schema_history`. Later schema changes should be added as new Flyway migrations.

After the backend has started, you can run this read-only verification query in Neon's **SQL Editor**:

```sql
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_type = 'BASE TABLE'
ORDER BY table_name;
```

The application tables are `evaluation_reports`, `interview_sessions`, `interview_turns`, `llm_audit_logs`, and `users`; `flyway_schema_history` is maintained by Flyway. If Flyway has not run, check the API service logs for its database connection/migration error before retrying.

## 2. Deploy with the Render Blueprint

1. In the [Render Dashboard](https://dashboard.render.com/), choose **New → Blueprint** and connect this repository.
2. Render reads [`render.yaml`](../render.yaml) and creates two public web services:
   - `round-forge-api`: Spring Boot REST API, health-checked at `/actuator/health`.
   - `round-forge-web`: Angular/Nginx frontend, health-checked at `/`.
3. In the API service's environment settings, provide the three Neon variables above, `PREPGUARD_JWT_SECRET_BASE64` (the generated Base64 value), and `GEMINI_API_KEY`.
4. Set `PREPGUARD_CORS_ALLOWED_ORIGINS` on the API service to the frontend's exact HTTPS origin, for example `https://round-forge-web.onrender.com` (no trailing slash). If Render assigned a different public hostname, use that exact hostname instead.
5. Set `API_BASE_URL` on the frontend service to the API's public HTTPS origin, for example `https://round-forge-api.onrender.com` (no trailing slash). Use the actual URL displayed in the Render dashboard.
6. Confirm both services use the same Render region. The browser calls the API directly; the frontend container only serves the Angular app. The frontend needs no API proxy configuration.
7. Deploy. Verify both health checks pass and the API logs show Flyway completed successfully. Open the frontend's public URL and register a test account.
8. For custom domains, set the API's CORS origin to the exact frontend domain and the frontend's `API_BASE_URL` to the API domain, both with `https://`.

Render assigns each service its own HTTPS URL. The production `API_BASE_URL` must be that public API origin, not `localhost` or a private Render hostname. For local Docker Compose only, the frontend uses `http://localhost:8080` to call the locally published backend port. The Angular development server continues to use its local `/api` proxy.

## 3. Verify the deployment

- Load the public frontend over HTTPS and register/login.
- Confirm authenticated API calls work from the frontend and that the browser's network panel shows requests going to the API's public HTTPS URL. Confirm the API's own public URL responds at `/actuator/health`.
- Confirm the five application tables and `flyway_schema_history` exist in Neon using the query above.
- Start an interview with synthetic data, exercise SSE streaming, and verify the completed report persists after an API restart.
- Review Render and Neon logs, usage, backup/restore settings, and billing alerts.

## Production limitations to resolve before real candidate data or scaling

The infrastructure can run on Render and Neon, but a successful deployment does not by itself make the application suitable for every production use:

- Authentication currently uses a one-hour JWT in browser `sessionStorage`; an XSS issue could expose it. Use a reviewed secure `HttpOnly` cookie design with CSRF protection before relying on it for sensitive accounts.
- Email verification and password reset are not implemented.
- Rate limiting and evaluation jobs are process-local/in-process. Keep the API at one instance; scaling or restarting it can reset limits or interrupt an evaluation. Use shared rate limiting and a durable job queue before horizontal scaling or requiring restart-safe reports.
- Configure Neon backup/retention and test restore procedures. Confirm privacy, retention, and regional terms for the LLM provider; do not send real candidate resumes to a provider plan whose terms do not meet your requirements.
- Set up alerts, logs, incident response, and an operational owner. Review privacy obligations and obtain appropriate user consent for resume and interview data processing.

For local development and Docker Compose, see [development.md](development.md).
