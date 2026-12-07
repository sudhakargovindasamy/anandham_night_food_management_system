# Anandham – Night Food Monitor

A hostel food management and responsibility scheduling web application for students at Anandham Foundation Hostel.

## Technology Stack

- **Frontend:** React.js, Vite, JavaScript (ES6+), CSS, React Router
- **Backend:** Java, Spring Boot, Maven, Spring Web, Spring Data JPA, Spring Security (JWT), Flyway
- **Database:** PostgreSQL

## Project Structure

```text
Anandham-Night-Food-Monitor/
│
├── frontend/                  # Independent React + Vite application
├── backend/                   # Independent Spring Boot + Maven application
├── documentation/             # Architecture, database, design system, and API docs
├── README.md
└── .gitignore
```

## Development Status

- **Phase 1 (Complete):** Environment inspection and project directory initialization.
- **Phase 2 (Complete):** Architecture, database schema, REST API specification, and design system documentation.
- **Phase 3 (Complete):** Frontend design tokens, shared UI components, AuthContext, layout, and role-aware pages.
- **Phase 4 (Complete):** PostgreSQL Flyway schema migrations, Spring Security JWT auth, rotation/fairness/notification/food/dashboard/history services, REST controllers, and integration tests.

## Running Locally

### 1. Backend (`backend/`)
1. Copy `backend/.env.example` to `backend/.env` and configure:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (Local PostgreSQL or Supabase PostgreSQL)
   - For **Supabase PostgreSQL**, copy the **Session pooler** URI (port `5432`, IPv4-compatible) from *Connect -> Session pooler* in Supabase and format as:
     `jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require`
     with `DB_USERNAME=postgres.<project-ref>` (avoid Transaction pooler `:6543` because Flyway uses advisory locks). Flyway will automatically create all tables (`V1`–`V6`) on startup.
   - `JWT_SECRET` (at least 32 characters)
   - `APP_ADMIN_USERNAME` and `APP_ADMIN_PASSWORD` (used to bootstrap the initial `ADMIN` account if none exists)
   - `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173`)
   - `SMS_PROVIDER` (`NONE` in dev or `HTTP_GATEWAY` with `SMS_API_URL`, `SMS_API_KEY`, `SMS_SENDER_ID`)
2. Run tests:
   ```bash
   cd backend
   mvn test
   ```
3. Start the API server (default `http://localhost:8080`, Swagger UI at `/swagger-ui.html`):
   ```bash
   cd backend
   mvn spring-boot:run
   ```

### 2. Frontend (`frontend/`)
1. Copy `frontend/.env.example` to `frontend/.env` (`VITE_API_BASE_URL=http://localhost:8080`).
2. Install dependencies, lint, and run the dev server (default `http://localhost:5173`):
   ```bash
   cd frontend
   npm install
   npm run lint
   npm run dev
   ```
