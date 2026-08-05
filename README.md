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

## Roadmap Ideas

- [ ] Auth (single-user login) if deploying somewhere public
- [ ] Reminders/email digest for upcoming follow-up dates
- [ ] Resume version tagging tied to actual resume files
- [ ] CSV export
- [ ] Deploy backend to AWS ECS/Fargate, frontend to S3 + CloudFront

## License

MIT
