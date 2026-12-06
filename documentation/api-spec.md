# REST API Specification – Anandham Night Food Monitor

Base URL: `/api` (default local server: `http://localhost:8080`)

## 1. Standard Error Response Format

All `4xx` / `5xx` errors return a consistent JSON structure via `@RestControllerAdvice`:

```json
{
  "timestamp": "2026-12-06T19:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/members",
  "fieldErrors": {
    "phoneNumber": "must be a valid 10-15 digit phone number"
  }
}
```

---

## 2. Endpoint Groups

### 2.1 Authentication (`/api/auth`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Public | Authenticate with `username` + `password`; returns JWT token & user profile (`role`, `memberId`, `fullName`) |
| `GET` | `/api/auth/me` | Authenticated | Return current authenticated user profile |
| `POST` | `/api/auth/change-password` | Authenticated | Change current user's password (verifies current password) |

### 2.2 Member Management (`/api/members`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/members` | `ADMIN` | List members (optional query `status=ACTIVE|INACTIVE`, `search=...`) |
| `GET` | `/api/members/{id}` | `ADMIN` | Get member details & linked username |
| `POST` | `/api/members` | `ADMIN` | Register new member (`memberCode`, `fullName`, `phoneNumber`, `registrationDate`, optional login credentials `username`, `initialPassword`) |
| `PUT` | `/api/members/{id}` | `ADMIN` | Update member details (`fullName`, `phoneNumber`, `memberCode`) |
| `PATCH` | `/api/members/{id}/deactivate` | `ADMIN` | Set member `status = INACTIVE` (also disables linked login account; preserves all history) |
| `PATCH` | `/api/members/{id}/activate` | `ADMIN` | Reactivate member (validates no active phone conflict) |

### 2.3 Cooking Scheduler (`/api/cooking-assignments`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/cooking-assignments` | Authenticated | List cooking assignments (`from`, `to` dates) |
| `GET` | `/api/cooking-assignments/today` | Authenticated | Get today's cooking assignment & partner details |
| `GET` | `/api/cooking-assignments/my` | `MEMBER` | Get logged-in member's upcoming & past cooking assignments |
| `POST` | `/api/cooking-assignments/generate` | `ADMIN` | Generate fair automatic cooking schedule for `startDate`..`endDate` |
| `PUT` | `/api/cooking-assignments/{id}/reassign` | `ADMIN` | Replace a cook (`slotOrder`, `newMemberId`, `reason`); logs history & sends change notification |
| `PATCH` | `/api/cooking-assignments/{id}/status` | `ADMIN` or assigned `MEMBER` | Update completion status (`PENDING` / `COMPLETED`) |

### 2.4 Cleaning Scheduler (`/api/cleaning-assignments`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/cleaning-assignments` | Authenticated | List cleaning assignments (`from`, `to` dates) |
| `GET` | `/api/cleaning-assignments/today` | Authenticated | Get today's cleaning assignment |
| `GET` | `/api/cleaning-assignments/my` | `MEMBER` | Get logged-in member's cleaning assignments |
| `POST` | `/api/cleaning-assignments/generate` | `ADMIN` | Generate fair automatic cleaning schedule for `startDate`..`endDate` (optional `allowSameDayOverlap`) |
| `PUT` | `/api/cleaning-assignments/{id}/reassign` | `ADMIN` | Reassign cleaner (`newMemberId`, `reason`); logs history & sends change notification |
| `PATCH` | `/api/cleaning-assignments/{id}/status` | `ADMIN` or assigned `MEMBER` | Mark cleaning `COMPLETED` or `PENDING` |

### 2.5 Daily Food Management (`/api/food`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/food/today` | Authenticated | Get today's planned food record and items |
| `GET` | `/api/food/{date}` | Authenticated | Get food record for `YYYY-MM-DD` |
| `GET` | `/api/food` | Authenticated | List food records by date range (`from`, `to`) |
| `PUT` | `/api/food/{date}` | `ADMIN` or assigned cook `MEMBER` for `{date}` | Create/update meal info, notes, and dynamic list of food items (`itemName`, `quantityOrPortion`, `notes`) |

### 2.6 Notifications (`/api/notifications`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/notifications/my` | Authenticated (`MEMBER` / `ADMIN`) | List current user's member notifications (with unread count) |
| `PATCH` | `/api/notifications/{id}/read` | Authenticated (recipient only) | Mark notification as read |
| `GET` | `/api/notifications` | `ADMIN` | View all notification dispatch logs (filter by `channel`, `deliveryStatus`, `type`) |
| `POST` | `/api/notifications/reminders/dispatch` | `ADMIN` | Trigger upcoming responsibility reminders for a target date (default: tomorrow) |

### 2.7 Dashboard (`/api/dashboard`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/dashboard/summary` | Authenticated | Returns live metrics: active member count, today's cooks/cleaner/food, pending & completed counts, upcoming 7-day schedule, and member-wise workload breakdown |

### 2.8 Assignment History (`/api/history`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/history` | Authenticated | Query historical records (`from`, `to`, `memberId`, `type`, `status`); `MEMBER` restricted to own `memberId` unless viewing general daily history if permitted |

---

## 3. OpenAPI / Swagger Documentation
- `springdoc-openapi-starter-webmvc-ui` (optional dev-friendly OpenAPI docs at `/swagger-ui.html` and `/v3/api-docs`) can be included so API contracts remain self-documented.
