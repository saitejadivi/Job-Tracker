# Job Application Tracker

A full-stack app for tracking job applications through the pipeline — applied, interviewing, offer, rejected, or ghosted — built with **Spring Boot 3 (Java 17)** on the backend and **React (Vite)** on the frontend.

Built as a personal project to explore the stack end-to-end (REST API design, JPA persistence, React state management) while actually being useful during a real job search.

## Features

- Log applications with company, role, status, dates, resume version used, job posting link, contact info, and notes
- Status pipeline: Applied → Interviewing → Offer / Rejected / Ghosted / Withdrawn
- Dashboard with total applications, interview rate, and offer rate
- Filterable table view
- Zero-setup local dev: backend runs on an in-memory H2 database by default; optional Postgres via Docker Compose for persistence

## Tech Stack

| Layer     | Tech |
|-----------|------|
| Backend   | Java 17, Spring Boot 3, Spring Data JPA, Bean Validation |
| Database  | H2 (default, in-memory) or PostgreSQL (optional, via Docker) |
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
├── docker-compose.yml   # Optional Postgres for persistence
└── README.md
```

## Getting Started

### Prerequisites

- Java 17+
- Maven (or use the included wrapper, if you add one via `mvn -N io.takari:maven:wrapper`)
- Node.js 18+

### 1. Run the backend

The app now requires a login (username `admin`, password `changeme` by default for local dev — override with `APP_USERNAME`/`APP_PASSWORD` env vars if you want, but it's not necessary just to run locally).

```bash
cd backend
mvn spring-boot:run
```

The API starts on `http://localhost:8080`. It uses an in-memory H2 database by default, so there's nothing else to configure — data resets each time you restart the app.

To persist data across restarts, spin up Postgres and run with the `postgres` profile instead:

```bash
docker compose up -d
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

### 2. Run the frontend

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

The tracker can scan your Gmail inbox for job application confirmation emails (ATS platforms like Greenhouse, Lever, Workday, iCIMS, etc., plus generic "thank you for applying" emails) and let you review and import them — nothing is added without your approval.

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
- Tokens are stored in your local database only (H2 or your Postgres instance) — never sent anywhere else.
- Company/role extraction is heuristic (regex + sender domain parsing), not perfect — that's why the review step exists before anything is imported.

## Deploying Live (with Password Protection)

The app has no built-in login by default in local dev (the H2/localhost setup trusts your own machine). Once you deploy it somewhere public, it's protected by a simple username/password gate — nobody else can open it even with the URL.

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
