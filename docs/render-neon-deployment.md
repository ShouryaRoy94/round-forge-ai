# Production deployment on Render and Neon

This guide deploys the Angular frontend and Spring Boot API as separate Render services and uses Neon for PostgreSQL. The public frontend proxies `/api` requests (including SSE) to the private API service; the API is not directly exposed to the internet. Flyway applies the database migrations automatically when the API starts.

## Before you deploy

- Push this repository to a GitHub repository accessible to Render.
- Create a Neon project in the same or a nearby region as the Render services.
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
2. Render reads [`render.yaml`](../render.yaml) and creates:
   - `round-forge-api`: private Spring Boot API.
   - `round-forge-web`: public Angular/Nginx frontend, health-checked at `/`.
3. In the API service's environment settings, provide the three Neon variables above, `PREPGUARD_JWT_SECRET_BASE64` (the generated Base64 value), and `GEMINI_API_KEY`. The blueprint prompts for values marked `sync: false`.
4. Confirm both services use the same Render region. The API listens on Render's injected `PORT`; the web service proxies to its private internal address.
5. Deploy. Verify the API service is running and its logs show Flyway completed successfully. Then open the `round-forge-web` `onrender.com` URL and register a test account.
6. For a custom frontend domain, configure it on the Render web service. The browser uses the same-origin `/api` proxy, so no public API URL or cross-origin setup is needed.

The frontend container uses Render's injected `PORT` and `BACKEND_URL`; do not point `BACKEND_URL` at a public API URL. For local Docker Compose, these values are set to port 80 and `http://backend:8080`.

## 3. Verify the deployment

- Load the public frontend over HTTPS and register/login.
- Confirm authenticated API calls work through the frontend and the API service is running in Render.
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
