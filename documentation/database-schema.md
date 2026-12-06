# Database Schema – Anandham Night Food Monitor (PostgreSQL)

## 1. Entity Relationship Diagram

```mermaid
erDiagram
    ROLES ||--o{ USERS : "assigned to"
    MEMBERS ||--o| USERS : "linked account"
    MEMBERS ||--o{ COOKING_ASSIGNMENT_MEMBERS : "cooks on"
    COOKING_ASSIGNMENTS ||--|{ COOKING_ASSIGNMENT_MEMBERS : "has 2 cooks"
    MEMBERS ||--o{ CLEANING_ASSIGNMENTS : "cleans on"
    COOKING_ASSIGNMENTS ||--o| FOOD_RECORDS : "planned meal"
    FOOD_RECORDS ||--o{ FOOD_ITEMS : "contains items"
    MEMBERS ||--o{ FOOD_ITEMS : "added by"
    MEMBERS ||--o{ NOTIFICATIONS : "receives"
    MEMBERS ||--o{ ASSIGNMENT_HISTORY : "audit trail"

    ROLES {
        bigint id PK
        varchar name UK
    }
    MEMBERS {
        bigint id PK
        varchar member_code UK
        varchar full_name
        varchar phone_number
        date registration_date
        varchar status
        timestamptz deactivated_at
    }
    USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        bigint role_id FK
        bigint member_id FK
        boolean enabled
    }
    COOKING_ASSIGNMENTS {
        bigint id PK
        date assignment_date UK
        varchar status
        timestamptz completed_at
    }
    COOKING_ASSIGNMENT_MEMBERS {
        bigint id PK
        bigint cooking_assignment_id FK
        bigint member_id FK
        smallint slot_order
    }
    CLEANING_ASSIGNMENTS {
        bigint id PK
        date assignment_date UK
        bigint member_id FK
        varchar status
        timestamptz completed_at
    }
    FOOD_RECORDS {
        bigint id PK
        date assignment_date UK
        bigint cooking_assignment_id FK
        varchar meal_info
        text notes
        bigint last_updated_by_member_id FK
    }
    FOOD_ITEMS {
        bigint id PK
        bigint food_record_id FK
        varchar item_name
        varchar quantity_or_portion
        text notes
        bigint added_by_member_id FK
    }
    NOTIFICATIONS {
        bigint id PK
        bigint recipient_member_id FK
        varchar recipient_phone
        varchar type
        varchar channel
        varchar delivery_status
        boolean is_read
        timestamptz sent_at
    }
    ASSIGNMENT_HISTORY {
        bigint id PK
        varchar assignment_type
        date assignment_date
        bigint member_id FK
        varchar action
        bigint performed_by_user_id FK
    }
```

---

## 2. Table Definitions & Constraints

### 2.1 `roles`
- `id BIGSERIAL PRIMARY KEY`
- `name VARCHAR(20) NOT NULL UNIQUE` (`'ADMIN'`, `'MEMBER'`)

### 2.2 `members`
- `id BIGSERIAL PRIMARY KEY`
- `member_code VARCHAR(30) NOT NULL UNIQUE` (Unique Member ID, e.g., `ANF-001`)
- `full_name VARCHAR(120) NOT NULL`
- `phone_number VARCHAR(20) NOT NULL`
- `registration_date DATE NOT NULL DEFAULT CURRENT_DATE`
- `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` (`CHECK (status IN ('ACTIVE', 'INACTIVE'))`)
- `deactivated_at TIMESTAMPTZ NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Partial Unique Index:** `CREATE UNIQUE INDEX uq_members_active_phone ON members (phone_number) WHERE status = 'ACTIVE';`
  - Prevents duplicate active registrations with the same phone number while preserving inactive historical records.

### 2.3 `users`
- `id BIGSERIAL PRIMARY KEY`
- `username VARCHAR(60) NOT NULL UNIQUE`
- `password_hash VARCHAR(255) NOT NULL`
- `role_id BIGINT NOT NULL REFERENCES roles(id)`
- `member_id BIGINT NULL UNIQUE REFERENCES members(id) ON DELETE RESTRICT`
- `enabled BOOLEAN NOT NULL DEFAULT TRUE`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

### 2.4 `cooking_assignments` & `cooking_assignment_members`
- `cooking_assignments`:
  - `id BIGSERIAL PRIMARY KEY`
  - `assignment_date DATE NOT NULL UNIQUE`
  - `status VARCHAR(20) NOT NULL DEFAULT 'PENDING'` (`CHECK (status IN ('PENDING', 'COMPLETED'))`)
  - `completed_at TIMESTAMPTZ NULL`
  - `notes TEXT NULL`
  - `created_by_user_id BIGINT NULL REFERENCES users(id)`
  - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
  - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `cooking_assignment_members`:
  - `id BIGSERIAL PRIMARY KEY`
  - `cooking_assignment_id BIGINT NOT NULL REFERENCES cooking_assignments(id) ON DELETE CASCADE`
  - `member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT`
  - `slot_order SMALLINT NOT NULL CHECK (slot_order IN (1, 2))`
  - `UNIQUE (cooking_assignment_id, member_id)`
  - `UNIQUE (cooking_assignment_id, slot_order)`
  - Index on `(member_id)` for fast fairness count & history lookups.

### 2.5 `cleaning_assignments`
- `id BIGSERIAL PRIMARY KEY`
- `assignment_date DATE NOT NULL UNIQUE`
- `member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT`
- `status VARCHAR(20) NOT NULL DEFAULT 'PENDING'` (`CHECK (status IN ('PENDING', 'COMPLETED'))`)
- `completed_at TIMESTAMPTZ NULL`
- `completed_by_user_id BIGINT NULL REFERENCES users(id)`
- `notes TEXT NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- Index on `(member_id, assignment_date)`.

### 2.6 `food_records` & `food_items`
- `food_records`:
  - `id BIGSERIAL PRIMARY KEY`
  - `assignment_date DATE NOT NULL UNIQUE`
  - `cooking_assignment_id BIGINT NULL REFERENCES cooking_assignments(id) ON DELETE SET NULL`
  - `meal_info VARCHAR(255) NULL`
  - `notes TEXT NULL`
  - `last_updated_by_member_id BIGINT NULL REFERENCES members(id) ON DELETE RESTRICT`
  - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
  - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `food_items`:
  - `id BIGSERIAL PRIMARY KEY`
  - `food_record_id BIGINT NOT NULL REFERENCES food_records(id) ON DELETE CASCADE`
  - `item_name VARCHAR(120) NOT NULL`
  - `quantity_or_portion VARCHAR(80) NULL`
  - `notes VARCHAR(255) NULL`
  - `added_by_member_id BIGINT NULL REFERENCES members(id) ON DELETE RESTRICT`
  - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
  - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

### 2.7 `notifications`
- `id BIGSERIAL PRIMARY KEY`
- `recipient_member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT`
- `recipient_phone VARCHAR(20) NOT NULL`
- `type VARCHAR(40) NOT NULL` (`COOKING_ASSIGNED`, `CLEANING_ASSIGNED`, `UPCOMING_REMINDER`, `ASSIGNMENT_CHANGED`)
- `channel VARCHAR(20) NOT NULL` (`IN_APP`, `SMS`)
- `title VARCHAR(150) NOT NULL`
- `message TEXT NOT NULL`
- `reference_date DATE NULL`
- `delivery_status VARCHAR(35) NOT NULL` (`PENDING`, `SENT`, `FAILED`, `PROVIDER_NOT_CONFIGURED`)
- `provider_name VARCHAR(50) NULL`
- `provider_message_id VARCHAR(120) NULL`
- `error_message TEXT NULL`
- `is_read BOOLEAN NOT NULL DEFAULT FALSE`
- `sent_at TIMESTAMPTZ NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

### 2.8 `assignment_history`
- `id BIGSERIAL PRIMARY KEY`
- `assignment_type VARCHAR(20) NOT NULL CHECK (assignment_type IN ('COOKING', 'CLEANING'))`
- `assignment_date DATE NOT NULL`
- `member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT`
- `action VARCHAR(30) NOT NULL` (`ASSIGNED`, `REASSIGNED_FROM`, `REASSIGNED_TO`, `COMPLETED`, `STATUS_UPDATED`)
- `performed_by_user_id BIGINT NULL REFERENCES users(id)`
- `details TEXT NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- Index on `(assignment_date, assignment_type)` and `(member_id, assignment_date)`.

---

## 3. Migration Strategy

- Managed via **Flyway** (`classpath:db/migration/V1__init_schema.sql`, `V2__seed_roles.sql`) so PostgreSQL-specific features (partial unique index, check constraints) are deterministic and Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`.
