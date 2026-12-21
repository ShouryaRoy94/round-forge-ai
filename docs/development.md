# Round Forge AI local development only

This guide is for local development and testing only. It does not configure production services. For the deployed Render frontend/API and Supabase database, follow the [production deployment guide](render-supabase-deployment.md).

The examples below use local Docker Compose or a local Angular dev server. The Gemini Developer API Free tier has important privacy and terms restrictions; read the warning below before using it.

## What is free, and what to choose

- **Database: Supabase PostgreSQL.** Use the Session pooler for the application, including Flyway migrations. Choose a database region close to the Render services and your users; the current Render Blueprint is in Singapore.
- **LLM: Gemini Developer API Free.** `gemini-3.5-flash-lite` currently lists free token input/output. Its request rate limits are separate, model-specific, and may change; check the limits shown for your AI Studio project. Do not use a paid API key or enable billing if you require a hard $0 spend.
- **Important privacy and terms warning:** Google says content submitted to unpaid Gemini services may be used to improve products and may be reviewed by people, and explicitly says not to submit sensitive, confidential, or personal information. Its current terms also restrict how unpaid services may be used in consumer-facing applications and by region. For this free setup, use synthetic resumes and fake job descriptions only. For real resumes, choose a local model such as Ollama (not wired into this configuration yet), or a provider/tier whose data terms meet your requirements.
- **Local PostgreSQL alternative:** Docker Compose can run PostgreSQL locally if Docker Desktop is installed and running; this costs no hosted database fee.

Official references: [Supabase documentation](https://supabase.com/docs), [Supabase pricing](https://supabase.com/pricing), [Gemini API pricing](https://ai.google.dev/gemini-api/docs/pricing), [Gemini API key setup](https://ai.google.dev/gemini-api/docs/api-key), and [Gemini API terms/data use](https://ai.google.dev/gemini-api/docs/terms).

## 1. Install local tools

Install:

- Java 21
- Node.js 22.22.3 or newer on the Node 22 line, plus npm
- Git
- Optional: Docker Desktop, if you prefer the local PostgreSQL container

From the repository root, install frontend dependencies:

```powershell
Set-Location frontend
npm ci
Set-Location ..
```

The backend Gradle wrapper downloads the Gradle version used by this project.

## 2. Configure Supabase PostgreSQL

1. Create a project in [Supabase](https://supabase.com/). Choose a region near the Render services and users. Singapore is a good match for the included Render Blueprint; choose Mumbai if your services and users are primarily in India and the resulting cross-region latency is acceptable.
2. In **Project Settings → Database → Connect**, choose **Session pooler** and copy the host, port (`5432`), database (`postgres`), username, and database password. The username is typically `postgres.<project-ref>`; use the exact values shown for your project.
3. Use the Session pooler, not the Transaction pooler (normally port `6543`). A persistent session supports Flyway DDL and advisory locks and avoids transaction-pooler limitations.
4. Build the JDBC URL from the Session pooler host:

   ```text
   jdbc:postgresql://YOUR-SESSION-POOLER-HOST:5432/postgres?sslmode=require
   ```

   Do not copy a libpq `channel_binding` option into the JDBC URL. This application uses the PostgreSQL JDBC driver; the URL above enables required TLS without URL rewriting.
5. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` in the ignored root `.env` file. Flyway creates the tables automatically when the backend starts. No manual SQL setup is required.

### Local Docker PostgreSQL

The Compose file supplies PostgreSQL 16. To start it locally:

1. Start Docker Desktop and wait for its engine to become ready.
2. From the repository root, start PostgreSQL:

   ```powershell
   docker compose --profile local-db up -d postgres
   ```

3. Confirm the container is healthy and accepting connections:

   ```powershell
   docker compose ps
   docker compose exec -T postgres pg_isready -U roundforge -d roundforge
   ```

4. For a backend running directly on Windows, connect with `jdbc:postgresql://localhost:5432/roundforge`, username `roundforge`, and password `change-me-locally`. For the backend container, set the three `SPRING_DATASOURCE_*` values in `.env` to `jdbc:postgresql://postgres:5432/roundforge`, username `roundforge`, and password `change-me-locally`. The port is bound to localhost, not exposed to the LAN. This default password is for local development only.

Compose stores database files in the named `roundforge-postgres` volume, so stopping/recreating the container preserves data. `docker compose down` keeps the volume; do not add `-v` unless you intend to delete the database. Changing `POSTGRES_PASSWORD` after the volume has been initialized does not change the existing database user's password.

## 3. Create a Gemini API key

1. Open [Google AI Studio API keys](https://aistudio.google.com/apikey).
2. Create/select a project and create an API key. New keys are currently created as authorization keys by default; newly created keys may take up to a minute to activate.
3. Keep the key on the backend only. Never paste it into Angular code, browser storage, or a public repository.
4. Review the current [free-tier model list and rate limits](https://ai.google.dev/gemini-api/docs/pricing). The default model is `gemini-3.5-flash-lite`.

Again, use only synthetic candidate information with the unpaid tier.

## 4. Generate a local JWT signing secret

The backend signs login tokens itself. Generate a random secret of at least 32 bytes; do not reuse an API key or commit this value:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

Copy the printed Base64 value for the local environment variable in the next step. The app refuses to start with a missing, invalid, or short signing secret.

## 5. Start the backend

Open a PowerShell terminal at the repository root. The following values should match `.env`; use the Supabase Session pooler values by default, or local Docker values if you chose the local database. Never include angle brackets literally.

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://YOUR-SESSION-POOLER-HOST:5432/postgres?sslmode=require'
$env:SPRING_DATASOURCE_USERNAME = 'postgres.YOUR_PROJECT_REF'
$env:SPRING_DATASOURCE_PASSWORD = 'YOUR_SUPABASE_DATABASE_PASSWORD'
$env:PREPGUARD_CORS_ALLOWED_ORIGINS = 'http://localhost:4200'
$env:GEMINI_API_KEY = 'YOUR_GEMINI_API_KEY'
$env:PREPGUARD_JWT_SECRET_BASE64 = 'YOUR_GENERATED_BASE64_SECRET'
Set-Location backend
.\gradlew.bat bootRun
```

Keep that terminal open. Spring Boot should start on `http://localhost:8080`; Flyway applies `V1` and `V2` to the configured database. **Do not point this build at a database containing old OAuth-only users**: V2 requires a password hash for every account and removes the unused external-identity table.

Environment values set with `$env:` are local to that PowerShell process. If you want to use a root `.env` file instead, copy `.env.example` to `.env`, add the private values, and load it into the backend terminal before launching:

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
```

The `.env` file is git-ignored.

### Run the whole stack with Docker Compose

The Compose file builds Spring Boot and Angular and connects to the Supabase database configured in `.env`. PostgreSQL can optionally be run locally instead:

1. Create a private root `.env` from the example and edit it locally:

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

2. Set the Supabase Session pooler values in `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. Set `GEMINI_API_KEY` to your own key and `PREPGUARD_JWT_SECRET_BASE64` to a newly generated value from step 4. Never commit `.env`; do not put real keys in `.env.example`.
3. If an Angular dev server is already running on port 4200, stop it first. For Supabase, from the repository root, build and start the app services:

   ```powershell
   docker compose up --build -d
   docker compose ps
   docker compose logs --tail 100 backend
   ```

4. Wait for the backend to report that it started and Flyway completed, then open `http://localhost:4200`. The app's services are published only on localhost.

To run the same stack against the local PostgreSQL container, change the datasource settings as described above, then start the database and app services:

```powershell
docker compose --profile local-db up -d postgres
docker compose up --build -d backend frontend
```

To stop the stack without deleting the database, run `docker compose down`.

## 6. Start the Angular frontend

Open a second PowerShell terminal:

```powershell
Set-Location frontend
npm start
```

The Angular dev server starts at `http://localhost:4200` and proxies `/api` to the backend at port 8080.

## 7. Register and test

1. Open [http://localhost:4200](http://localhost:4200).
2. Select **Create account** and register with your email, name, and a password of at least 12 characters. Passwords are stored in PostgreSQL as BCrypt hashes (not plaintext).
3. The backend returns a short-lived signed JWT; the browser keeps it in session storage for the active tab. Sign in again after its one-hour expiry.
4. Start an interview. For free Gemini testing, use a fabricated resume and a non-confidential job description.

## Troubleshooting

- **Backend reports missing signing secret:** Set `PREPGUARD_JWT_SECRET_BASE64` in the same terminal that runs Gradle. It must decode from Base64 to at least 32 bytes.
- **Database connection fails:** Verify the Supabase Session pooler host and port `5432`, database, project-specific username, password, and `sslmode=require`. Confirm the URL points to the intended Supabase project.
- **Gemini 401:** Verify the API key and wait up to one minute after creating a new authorization key.
- **Gemini quota/rate error:** Check the model-specific AI Studio rate limit; free-tier availability is not an unlimited guarantee.
- **Frontend API request fails:** Confirm the backend is listening on port 8080; the Angular dev server proxies API requests there.
- **Port already in use:** Stop the other process using 4200 or 8080, or configure a different port.
- **Docker Desktop is unavailable:** Connect the backend directly to Supabase as described above; Docker is not required for local backend development.

This is a local development setup, not a production security review. For Render and Supabase deployment instructions, see the [production deployment guide](render-supabase-deployment.md). The guide also documents the remaining security and operational limitations to address before processing real candidate data or scaling the application.
