# Architecture

```mermaid
flowchart LR
    U[Employee / Support / Admin] --> R[React workspace]
    R -->|Bearer JWT / JSON| S[Spring Security]
    S --> C[REST controllers + validation]
    C --> T[Ticket service + authorization]
    T --> J[Spring Data JPA]
    J --> DB[(H2 local / MySQL)]
    T --> N[Notification service]
    N --> DB
    N -. optional .-> M[SMTP server]
    SLA[SLA scheduler / every minute] --> T
    C --> KB[Local knowledge assistant]
```

The frontend is built separately with Vite and served by Spring Boot as static assets. No cross-origin configuration is needed for the packaged app. During development Vite proxies API calls to Java. Request DTOs separate writable fields from persisted entities; account responses never expose password hashes. API responses use explicit ticket views so JPA relationships are not serialized.

`TicketService` enforces ownership and staff permissions, performs transactional updates, records ticket events, and rejects stale versions. Controllers fetch the current user's role and active state from the database, rather than trusting a stale role claim in a token. Public registration cannot choose a role. Stateless bearer-token authentication is used; CSRF is disabled because credentials are not cookie-based. Same-origin restrictions remain in effect.

```mermaid
erDiagram
    USERS ||--o{ TICKETS : requests
    USERS o|--o{ TICKETS : assigned
    TICKETS ||--o{ TICKET_HISTORY : records
    USERS o|--o{ TICKET_HISTORY : performs
    USERS ||--o{ NOTIFICATIONS : receives
    TICKETS ||--o{ NOTIFICATIONS : concerns
    USERS {
      bigint id PK
      string name
      string email UK
      string password_hash
      string role
      string department
      boolean active
      timestamp created_at
    }
    TICKETS {
      bigint id PK
      bigint version
      bigint requester_id FK
      bigint assignee_id FK
      string title
      string description
      string status
      string priority
      string category
      string department
      timestamp created_at
      timestamp updated_at
      timestamp due_at
      timestamp resolved_at
      string resolution
      boolean escalated
    }
    TICKET_HISTORY {
      bigint id PK
      bigint ticket_id
      bigint actor_id
      string actor_name
      string kind
      string message
      timestamp created_at
    }
    NOTIFICATIONS {
      bigint id PK
      bigint user_id
      bigint ticket_id
      string message
      boolean read
      timestamp created_at
    }
```

Tickets enforce requester and assignee foreign keys. Events and notifications reference ticket/user identifiers and retain actor names for historical context. Roles, categories, statuses, and SLA durations are Java enums/policies rather than separate lookup tables. Comments are `COMMENT` events in `ticket_history`. Departments are account attributes captured on each ticket at creation. These choices keep the portfolio implementation compact while retaining the business workflow.

The scheduler marks an active overdue ticket as escalated and records an event; repeated checks do not resend escalation until the ticket is reopened. Optimistic locking handles concurrent updates. In-app notifications are persisted in the ticket transaction. Optional SMTP sends are best-effort asynchronous operations, without durable retries.

## Source map

| Location | Responsibility |
| --- | --- |
| `frontend/src/main.jsx` | UI, page routing, dialogs, charts, role-specific navigation |
| `frontend/src/api.js` | Bearer token handling, fetch errors, shared formatting |
| `frontend/src/styles.css` | Responsive layouts and visual system |
| `SecurityConfig.java` | Stateless authentication and signing configuration |
| `AuthController.java` | Registration, login, account profiles |
| `ApiController.java` | Ticket/team/report/notification endpoints |
| `TicketService.java` | Transactional ticket workflows and ownership |
| `SlaScheduler.java` | Scheduled escalation |
| `KnowledgeBase.java` | Guides and local suggestions |
| `DataInitializer.java` | Idempotent demo data or initial administrator |
| `WorkflowTests.java` | HTTP integration tests against an isolated database |
