# ResolveHub

**A calmer workspace for IT support.** A complete Java and React service desk for employee requests, support workflows, SLA monitoring, and service analytics.

Built with Java 21, Spring Boot 4.2, Spring Security, JWT, Spring Data JPA, React 19, Vite, and MySQL. The default local setup uses a persistent H2 database so you can run it without installing MySQL.

## Public portfolio deployment

Source repository: [anurag2311/ResolveHub](https://github.com/anurag2311/ResolveHub).

The included `render.yaml` deploys the complete application as a **free Docker web service** in Singapore. Use [Deploy to Render](https://render.com/deploy?repo=https://github.com/anurag2311/ResolveHub) to provision it. Render generates a unique 256-bit signing secret; the Java runtime is configured for the free service's memory budget.

The cloud profile enables a visibly labeled public demo with sample accounts. **Use sample data only.** The free host sleeps after inactivity and its storage is ephemeral: tickets and accounts reset after redeployment/restart/spin-down. Initial requests may take about a minute to wake the service. Sample accounts are protected from role changes/disabling in this public demo so they remain available to reviewers. Register an additional sample user to explore role management. The local/MySQL configuration continues to support durable data.

Free-host behavior: [Render documentation](https://render.com/docs/free). A public portfolio demo is separate from a private production deployment with real employee data.

## Run locally

Requirements: **JDK 21+** (`JAVA_HOME` must point to your JDK), **Node.js 22.12+**, and internet access for the first dependency download. Maven is included through the wrapper.

From PowerShell in the project folder:

```powershell
.\start.ps1
```

Or run the commands manually:

```powershell
cd frontend
npm ci
npm run build
cd ..
.\mvnw.cmd spring-boot:run
```

Open **http://localhost:8080**. The Java server serves both the React app and API. Stop it with `Ctrl+C`. Your local data remains in `data/resolvehub.mv.db` between restarts.

On macOS/Linux, use `./mvnw` in place of `.\mvnw.cmd` (run `chmod +x mvnw` first if necessary).

### Sample workspace

On the first startup in default demo mode, ResolveHub creates six users and 24 example tickets. Use the **Admin**, **Support**, or **Employee** shortcuts on the sign-in screen, or sign in manually:

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@resolvehub.demo` | `ResolveHub123!` |
| Support engineer | `support@resolvehub.demo` | `ResolveHub123!` |
| Employee | `employee@resolvehub.demo` | `ResolveHub123!` |

Registration always creates an employee account. An admin can promote registered users from **Team members**. These are public sample credentials; use a fresh database and disable demo mode for deployment.

## Features

- Login and employee registration, BCrypt password hashing, signed eight-hour JWTs.
- Database-backed authorization: employees only see their own requests; support and admins see the service desk. Disabled accounts lose API access immediately.
- Ticket creation, categories, priorities, assignment, status changes, resolution notes, closure, and reopening.
- Shared comments and an append-only activity history with the actor and timestamp.
- Optimistic concurrency checks that reject stale ticket updates.
- Search, status tabs, priority/category/department/date filters, assignment queue, and pagination.
- Resolution SLA targets: Critical **4h**, High **8h**, Medium **24h**, Low **72h**. A scheduler checks every minute and escalates each breached active ticket once to admins.
- In-app notifications and optional SMTP email notifications.
- Dashboard charts, category distribution, average resolution time, SLA compliance, and CSV export with spreadsheet formula protection.
- Searchable knowledge base and a **local keyword assistant** that suggests a category, priority, and relevant guides. Suggestions require user review. No external AI service, API key, or data transfer is involved.
- Admin role management and account disabling. You cannot change your own access.
- Responsive interface, keyboard-accessible forms and dialogs, loading/error/empty states.
- Swagger UI, health monitoring, automated workflow tests, Docker packaging, and GitHub Actions CI.

### A typical workflow

1. Sign in as Employee and create a ticket. Optionally use **Suggest next steps** to find a relevant guide.
2. Sign out and sign in as Support. Open the ticket, assign it, and set it to **In progress**.
3. Exchange comments with the requester. Add resolution notes and set **Resolved**.
4. Close a resolved ticket once confirmed. A requester or support engineer can reopen it if the issue returns.
5. Check **Reports** and **Notifications** for service performance and updates.

The SLA uses elapsed hours, including weekends. Priority changes recalculate the deadline from creation; reopening starts a fresh deadline. Resolved and closed tickets are excluded from the active queue. The compliance metric measures resolved/closed tickets whose current resolution timestamp is within their current deadline.

## Development

Backend:

```powershell
.\mvnw.cmd spring-boot:run
```

Frontend, in another terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal (normally http://127.0.0.1:5173). Vite proxies `/api` and `/actuator` to port 8080. `npm run build` writes production assets to `src/main/resources/static`; rebuild after frontend changes when using only port 8080.

### Verification and packaging

```powershell
cd frontend
npm ci
npm run build
cd ..
.\mvnw.cmd verify
java -jar target/resolvehub-0.0.1-SNAPSHOT.jar
```

Tests use isolated in-memory databases and cover registration, authentication, ownership, permission boundaries, validation, the ticket lifecycle, stale updates, comments, notifications, SLA escalation, account disabling, exports, and API documentation. Avoid running multiple Maven builds simultaneously against the same `target` directory.

## API documentation

- Swagger UI: **http://localhost:8080/swagger-ui/index.html**
- OpenAPI JSON: **http://localhost:8080/v3/api-docs**
- Health: **http://localhost:8080/actuator/health**

In Swagger, call `POST /api/auth/login`, copy the returned `token`, select **Authorize**, and paste the token without the `Bearer ` prefix. Authentication endpoints do not require a token.

See [API examples](docs/API.md) for curl examples and [architecture](docs/ARCHITECTURE.md) for the data model and component diagram.

## MySQL and Docker

For an existing MySQL instance, create a UTF-8 database and configure environment variables before starting Java:

```sql
CREATE DATABASE resolvehub CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/resolvehub'
$env:DB_USERNAME = 'your-database-user'
$env:DB_PASSWORD = 'your-database-password'
.\mvnw.cmd spring-boot:run
```

The schema is initialized by Hibernate. For a deployed environment, use the isolated Compose configuration:

```powershell
Copy-Item .env.example .env
# Edit .env and replace every placeholder. Set your own random JWT_SECRET (64+ characters).
docker compose up --build -d
docker compose logs -f app
```

Compose starts MySQL, waits for its health check, builds React and Java, and runs the app as a non-root user. Port 8080 is bound to the local machine. Database state is stored in the `mysql-data` volume. `docker compose down` stops the stack and retains the volume.

Compose defaults to `DEMO_ENABLED=false`. On a fresh database, set `ADMIN_EMAIL` and `ADMIN_PASSWORD` (12+ characters) to create the first administrator. Subsequent startups retain the account. The default demo signing key is rejected when demo mode is disabled; a database containing the seeded demo admin is also rejected. `.env` is loaded by Docker Compose, **not** automatically by Spring Boot or `start.ps1`.

### Optional email

Set `MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_PORT`, and `MAIL_FROM`. For an authenticated provider, also set `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_AUTH=true`, and `MAIL_TLS=true` as required by that provider. Ticket creation, changes, assignments, comments, reopening, and SLA escalation generate notifications. Email delivery is asynchronous and best-effort; the in-app notification remains available if SMTP fails.

## Deployment notes

This repository is a runnable portfolio project. The free Render Blueprint above runs a shared sample workspace. For real business data, deploy the Docker image with a persistent MySQL database and configure the environment variables above.

Use HTTPS at the hosting proxy, unique secrets, a fresh non-demo database, and regular backups. Schema evolution currently uses Hibernate `ddl-auto=update`; plan versioned migrations before modifying a populated production schema. The current implementation loads visible tickets into memory for filtering and analytics, suitable for a portfolio/small workspace. Large deployments should add database pagination/aggregation, shared rate limiting, a durable email outbox, password recovery/email verification, and a secret manager. JWT logout clears the current browser's token; stolen tokens remain usable until expiry unless the account is disabled or the signing key changes. Tokens are kept in tab-scoped session storage.

The local assistant is deterministic. Generative AI/Spring AI and file attachments are extension points, not implemented features. MySQL Docker deployment and SMTP delivery require their external services; local H2 operation is self-contained.

### Technology references

Compatibility references: [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html), [springdoc releases](https://github.com/springdoc/springdoc-openapi/releases). Google Fonts is used for optional typography; system fonts work when offline.
