# Job Application Tracker

A full-stack app for tracking job applications through the pipeline — applied, interviewing, offer, rejected, or ghosted — built with **Spring Boot 3 (Java 17)** on the backend and **React (Vite)** on the frontend.

Built as a personal project to explore the stack end-to-end (REST API design, JPA persistence, React state management) while actually being useful during a real job search.

## Features

- Log applications with company, role, status, dates, resume version used, job posting link, contact info, and notes
- Status pipeline: Applied → Interviewing → Offer / Rejected / Ghosted / Withdrawn
- Dashboard with total applications, interview rate, and offer rate
- Filterable table view
- Data persists in Postgres by default (via Docker locally, via Railway's Postgres plugin in production) — nothing resets on restart

## Tech Stack

| Layer     | Tech |
|-----------|------|
| Backend   | Java 17, Spring Boot 3, Spring Data JPA, Bean Validation, Spring Security |
| Database  | PostgreSQL (Docker locally, Railway-managed in production) |
| Frontend  | React 18, Vite, Axios |

## Project Structure

```
job-tracker/
├── backend/            # Spring Boot REST API
│   └── src/main/java/com/saiteja/jobtracker/
│       ├── model/          # JPA entities
│       ├── repository/     # Spring Data repositories
│       ├── service/        # Business logic
│       ├── controller/     # REST endpoints
│       ├── dto/             # Response DTOs
│       └── config/          # CORS, exception handling
├── frontend/            # React + Vite app
│   └── src/
│       ├── components/      # UI components
│       ├── api.js           # API client
│       └── App.jsx
├── docker-compose.yml   # Local Postgres (required for local dev)
└── README.md
```

## Getting Started

### Prerequisites

- Java 17+
- Maven
- Node.js 18+
- Docker Desktop (for local Postgres — the app won't start without a database to connect to)

### 1. Start Postgres

```bash
docker compose up -d
```

This starts a Postgres container matching the credentials the backend expects by default — nothing else to configure for local dev.

### 2. Run the backend

The app requires a login (username `admin`, password `changeme` by default for local dev — override with `APP_USERNAME`/`APP_PASSWORD` env vars if you want, but not necessary just to run locally).

```bash
cd backend
mvn spring-boot:run
```

The API starts on `http://localhost:8080` and connects to the Postgres container automatically. Data now survives backend restarts — stop and restart `mvn spring-boot:run` as many times as you like and your applications will still be there, as long as the Postgres container (`docker compose up -d`) is still running.

### 3. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

The app opens at `http://localhost:5173` and talks to the API at `localhost:8080`.

## API Reference

| Method | Endpoint                  | Description                  |
|--------|----------------------------|-------------------------------|
| GET    | `/api/applications`        | List all applications        |
| GET    | `/api/applications/{id}`   | Get a single application     |
| POST   | `/api/applications`        | Create an application        |
| PUT    | `/api/applications/{id}`   | Update an application        |
| DELETE | `/api/applications/{id}`   | Delete an application        |
| GET    | `/api/applications/stats`  | Aggregate dashboard stats     |

## Gmail Auto-Detection

The tracker can scan your Gmail inbox for job application confirmation emails **and rejection emails** (ATS platforms like Greenhouse, Lever, Workday, iCIMS, etc., plus generic "thank you for applying"/"unfortunately"/"other candidates" phrasing) and let you review and import them — nothing is added without your approval.

Every candidate email's full body is read (not just the subject line) to extract company, role, and status as accurately as possible — the review screen lets you fix anything it gets wrong, including overriding the detected status before import.

### AI-powered reading (optional, recommended)

By default, extraction uses regex pattern-matching, which works reasonably well but struggles with unusual phrasing (e.g. mistaking an office address for a company name). Set an Anthropic API key and the scan uses **Claude to actually read each email** instead — far more accurate, especially for company names buried in ATS-platform emails and for distinguishing genuine rejections from other content.

1. Get a key from [console.anthropic.com](https://console.anthropic.com) (Settings → API Keys)
2. Set it as an environment variable: `ANTHROPIC_API_KEY=your-key-here`
3. Restart the backend — no other config needed. If the key isn't set, the app automatically falls back to the regex heuristics, so this is entirely optional.

**Cost:** each email costs a fraction of a cent (using Claude Haiku, a small fast model well-suited to this kind of extraction). A first scan of a few hundred emails might cost a few cents total; incremental scans after that only process new, not-yet-imported emails, so they're much cheaper.

### 1. Create a Google Cloud project and OAuth credentials

1. Go to [console.cloud.google.com](https://console.cloud.google.com), create a new project (or use an existing one).
2. Go to **APIs & Services → Library**, search for "Gmail API", and enable it.
3. Go to **APIs & Services → OAuth consent screen**. Choose "External" (unless you have Workspace), fill in the required fields (app name, your email). Under Scopes, add `.../auth/gmail.readonly`. Under Test users, add your own Gmail address — while the app is unpublished, only test users can authorize it.
4. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**. Application type: "Web application". Under Authorized redirect URIs, add:
   ```
   http://localhost:8080/api/gmail/callback
   ```
5. Copy the generated **Client ID** and **Client Secret**.

### 2. Set environment variables

Before starting the backend, set:

```bash
# macOS/Linux
export GOOGLE_CLIENT_ID=your-client-id
export GOOGLE_CLIENT_SECRET=your-client-secret

# Windows PowerShell
$env:GOOGLE_CLIENT_ID="your-client-id"
$env:GOOGLE_CLIENT_SECRET="your-client-secret"
```

Then run the backend as usual (`mvn spring-boot:run`) in the *same terminal session* where you set these.

### 3. Connect and scan

1. Open the tracker frontend. You'll see a "Connect Gmail" panel.
2. Click it — you'll go through Google's consent screen (since the app is unpublished, you'll see an "unverified app" warning; click "Advanced → Go to [app name] (unsafe)" — this is expected for a personal project only you use).
3. Once connected, click "Scan inbox". It searches the last 180 days for likely application emails.
4. Review the detected list — edit company/role fields as needed, uncheck anything wrong, then "Import selected".

### Notes

- Access is **read-only** (`gmail.readonly` scope) — the app can never send, delete, or modify your email.
- Tokens are stored in your local Postgres database only — never sent anywhere else.
- Company/role extraction is heuristic (regex + sender domain parsing), not perfect — that's why the review step exists before anything is imported.

## Deploying Live (with Password Protection)

The app requires a login everywhere, including local dev (defaults to `admin`/`changeme` locally — see above). Once you deploy it somewhere public, set real credentials via env vars so nobody else can open it even with the URL.

### 1. Set your login credentials and CORS origin on the backend

Whichever host you use (Railway, Render, etc.), set these environment variables:

```bash
APP_USERNAME=pick-a-username
APP_PASSWORD=pick-a-strong-password
APP_ALLOWED_ORIGINS=https://your-frontend.vercel.app
GOOGLE_CLIENT_ID=your-client-id
GOOGLE_CLIENT_SECRET=your-client-secret
GOOGLE_REDIRECT_URI=https://your-backend-url/api/gmail/callback
FRONTEND_URL=https://your-frontend.vercel.app
```

**Never leave `APP_USERNAME`/`APP_PASSWORD` at their defaults (`admin`/`changeme`) on a public deployment.**

### 2. Point the frontend at your deployed backend

In your Vercel project settings, add an environment variable:

```
VITE_API_URL=https://your-backend-url/api
```

### 3. Deploy

- **Backend**: Railway → New Project → Deploy from GitHub → root directory `backend` → add a Postgres plugin → add the env vars above → it builds and gives you a live URL.
- **Frontend**: Vercel → Import repo → root directory `frontend` → add `VITE_API_URL` → deploy.

### 4. Update Google OAuth redirect URI

In Google Cloud Console → Credentials → your OAuth client, add your production callback URL (`https://your-backend-url/api/gmail/callback`) alongside the localhost one — you can keep both for local + production use.

### How the login works

- The whole API (except the Gmail OAuth callback endpoint, which Google calls directly) requires HTTP Basic Auth.
- The frontend shows a login screen first; once you sign in, it stores your credentials in the browser and attaches them to every request.
- A wrong password gets rejected with a 401 and the login screen reappears.
- This is intentionally simple (single shared account) since it's a personal tool for one person — not built for multiple users.

## Roadmap Ideas

- [ ] Auth (single-user login) if deploying somewhere public
- [ ] Reminders/email digest for upcoming follow-up dates
- [ ] Resume version tagging tied to actual resume files
- [ ] CSV export
- [ ] Deploy backend to AWS ECS/Fargate, frontend to S3 + CloudFront

## License

MIT
