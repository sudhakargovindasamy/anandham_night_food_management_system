# System Architecture – Anandham Night Food Monitor

## 1. Architectural Overview

Anandham – Night Food Monitor follows a decoupled client-server REST architecture:

- **Frontend (`frontend/`):** React.js + Vite SPA communicating strictly via HTTP REST APIs using JSON DTOs and Bearer JWT authentication.
- **Backend (`backend/`):** Layered Spring Boot 4.x application (Java 21 target) enforcing business rules, scheduling fairness, authentication, and role/ownership authorization.
- **Database:** PostgreSQL 16 with Flyway schema migrations and Spring Data JPA.

```text
[React + Vite SPA :5173]  ──(HTTPS/HTTP JSON + JWT)──>  [Spring Boot REST API :8080]
                                                                 │
                                                                 ▼
                                                        [PostgreSQL 16 :5432]
                                                                 │
                                               (Optional) ──> [External SMS Gateway]
```

---

## 2. Backend Layered Package Structure

```text
com.anandham.foodmonitor/
├── config/          # CORS, OpenAPI, async/scheduling config, Jackson settings
├── controller/      # Thin REST controllers (request validation + DTO mapping only)
├── service/         # Core business logic, transaction boundaries, ownership checks
├── repository/      # Spring Data JPA repositories and aggregate queries
├── entity/          # JPA entities & enums
├── dto/             # Request/Response records & error payloads (no entity leakage)
├── exception/       # Domain exceptions & global @RestControllerAdvice handler
├── security/        # Spring Security filter chain, JWT encoder/decoder, UserPrincipal
├── notification/    # SmsGateway abstraction, provider implementations, dispatcher
└── scheduler/       # Scheduled reminder jobs (Spring @Scheduled)
```

### Layering Rules
1. **Controllers** never contain business logic or call repositories directly.
2. **Services** own `@Transactional` boundaries, authorization ownership assertions, and domain validation.
3. **Entities** are never serialized directly in HTTP responses; all endpoints accept and return **DTOs**.

---

## 3. Rotation Algorithm Design

Cooking and cleaning rotations run independently in `CookingRotationService` and `CleaningRotationService` inside `@Transactional` methods.

### 3.1 Fairness & Tie-Breaking Ordering
Eligible `ACTIVE` members are ordered deterministically using persisted history (across all months and years):

1. **Lowest cumulative assignment count** for that responsibility type (`COUNT` from persisted assignments).
2. **Oldest last-assigned date** for that responsibility type (`NULLS FIRST`, so new or never-assigned members are prioritized fairly).
3. **Earliest registration date** (`registration_date ASC`).
4. **Lowest `member.id`** (`id ASC`) as a final deterministic tie-breaker.

### 3.2 Cooking Scheduler Rules
- Assigns **2 distinct `ACTIVE` members** per `assignment_date`.
- Excludes members already assigned to cleaning on `assignment_date` (when cleaning already exists for that date).
- Requires at least 2 eligible `ACTIVE` members; otherwise throws `InsufficientEligibleMembersException` (`409 Conflict`) without creating partial records.
- Also tracks pair diversity: when multiple candidates tie on `(count, lastDate)`, prefers avoiding repeating the immediately previous day's exact pair.

### 3.3 Cleaning Scheduler Rules
- Assigns **1 `ACTIVE` member** per `assignment_date`.
- Excludes members already assigned to cooking on `assignment_date` by default.
- If no non-cooking `ACTIVE` member exists (e.g., fewer than 3 active members when cooking already has 2), throws `InsufficientEligibleMembersException` (`409 Conflict`) with a clear explanation (Admin may optionally pass `allowSameDayOverlap=true` only as an explicit override).

### 3.4 Concurrency & Idempotency Protection
- `cooking_assignments.assignment_date` and `cleaning_assignments.assignment_date` have database `UNIQUE` constraints.
- Schedule generation acquires a PostgreSQL transaction-scoped advisory lock (`pg_advisory_xact_lock`) keyed by responsibility type + date before selecting candidates, preventing race conditions and duplicate writes under concurrent requests.
- Existing assignments are **never** silently overwritten; re-generating an already-scheduled date skips or returns a conflict/summary clearly.

---

## 4. Security & Authorization Design

### 4.1 Authentication
- Stateless JWT via `spring-boot-starter-security` and `spring-boot-starter-oauth2-resource-server` (HMAC-SHA256 `JwtEncoder`/`JwtDecoder` configured from `JWT_SECRET` environment variable).
- Passwords hashed with `BCryptPasswordEncoder`.
- **No public self-registration.** An initial `ADMIN` account is bootstrapped on startup only if no `ADMIN` user exists (via `APP_ADMIN_USERNAME` and `APP_ADMIN_PASSWORD` environment variables).
- Admins provision member login accounts when registering/editing members.

### 4.2 Role & Ownership Enforcement
- **URL + Method Security (`@PreAuthorize`)** protects all endpoints except `/api/auth/login` and `/actuator/health` (plus Swagger docs if enabled in dev).
- **Resource Ownership Checks** in service layer:
  - `MEMBER` can update **daily food** only for dates where they are one of the two assigned cooks.
  - `MEMBER` can update **cleaning status** only on their own cleaning assignment.
  - `MEMBER` can read/mark-read only their own notifications and view their own assignment history.

---

## 5. Notification Abstraction Design

- **`SmsGateway` interface** (`NotificationDeliveryResult sendSms(String phoneNumber, String message)`).
- Provider selected via `SMS_PROVIDER` environment variable:
  - `NONE` (default in dev): Does **not** fake SMS delivery; records `delivery_status = 'PROVIDER_NOT_CONFIGURED'` for `SMS` channel while still creating an `IN_APP` notification (`delivery_status = 'SENT'`).
  - `HTTP_GATEWAY`: Dispatches via configured `SMS_API_URL`, `SMS_API_KEY`, `SMS_SENDER_ID`, recording actual provider `provider_message_id` (`SENT`) or error (`FAILED`) with `sent_at` timestamp.
- **Triggers:**
  - Cooking assignment created or reassigned (`COOKING_ASSIGNED`, `ASSIGNMENT_CHANGED`).
  - Cleaning assignment created or reassigned (`CLEANING_ASSIGNED`, `ASSIGNMENT_CHANGED`).
  - Upcoming responsibility reminder (`UPCOMING_REMINDER`) via scheduled job / Admin trigger for tomorrow's assignments.

---

## 6. Frontend Architecture (`frontend/src/`)

- **Router:** `react-router-dom` with `ProtectedRoute` and role-aware navigation.
- **State / Context:** `AuthContext` for JWT session & current user profile (`/api/auth/me`).
- **Service Layer (`services/`):** Centralized `apiClient` injecting `Authorization: Bearer <token>` and handling `401`/`403`/validation errors uniformly, using `import.meta.env.VITE_API_BASE_URL`.
- **Design System (`styles/`):** CSS custom properties (`tokens.css`), typography, reset, and reusable component stylesheets.
