# API guide

All API responses use JSON except CSV export and empty success responses. All protected requests need `Authorization: Bearer <token>`. Replace sample IDs with values returned by your running instance.

## Sign in

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@resolvehub.demo","password":"ResolveHub123!"}'
```

Copy `token` from the response. On Windows PowerShell, use `curl.exe` for these examples or `Invoke-RestMethod` with a JSON body.

## Create a request

```bash
curl -X POST http://localhost:8080/api/tickets \
  -H 'Authorization: Bearer YOUR_TOKEN' \
  -H 'Content-Type: application/json' \
  -d '{"title":"VPN disconnects after sign-in","description":"The approved VPN client disconnects after five minutes. I restarted it and confirmed internet connectivity.","category":"NETWORK","priority":"HIGH"}'
```

## Update a ticket

Fetch the latest ticket first and send its current `version`. This prevents overwriting a teammate's changes.

```bash
curl -X PATCH http://localhost:8080/api/tickets/1 \
  -H 'Authorization: Bearer YOUR_TOKEN' \
  -H 'Content-Type: application/json' \
  -d '{"version":0,"status":"IN_PROGRESS","priority":"HIGH","assigneeId":2,"resolution":""}'
```

Support/admin access is required. The assignee must be an active support engineer or admin. Use `null` to unassign. Resolution notes are required for `RESOLVED` and `CLOSED`; a ticket must be resolved before it can be closed.

## Endpoint reference

| Method / path | Purpose | Access |
| --- | --- | --- |
| `POST /api/auth/register` | Create employee (`name`, `email`, `password`, `department`) | Public |
| `POST /api/auth/login` | Obtain a signed JWT | Public |
| `GET /api/auth/me` | Current profile | Signed in |
| `GET /api/tickets` | Search visible tickets | Signed in; employee scope enforced |
| `POST /api/tickets` | Raise a request | Signed in |
| `GET /api/tickets/{id}` | Ticket details | Owner / staff |
| `PATCH /api/tickets/{id}` | Assign / prioritize / change status | Staff |
| `POST /api/tickets/{id}/reopen` | Reopen resolved/closed ticket | Owner / staff |
| `GET /api/tickets/{id}/events` | Comments and audit history | Owner / staff |
| `POST /api/tickets/{id}/comments` | Add `message` | Owner / staff |
| `GET /api/dashboard` | Scoped metrics and seven-day trend | Signed in |
| `GET /api/team` | User directory / assignment candidates | Signed in; employee gets active staff only |
| `PATCH /api/team/{id}` | Set `role` and `active` | Admin, except self |
| `GET /api/notifications` | Latest 50 personal notifications | Signed in |
| `POST /api/notifications/read` | Mark latest notifications read | Signed in |
| `GET /api/knowledge` | Knowledge guides | Signed in |
| `POST /api/assist` | Local classification and guides for `text` | Signed in |
| `GET /api/reports/tickets.csv` | Download all visible tickets | Staff |
| `GET /actuator/health` | Minimal application health | Public |

Ticket list parameters: `q`, `status`, `priority`, `category`, `department`, `from`, `to` (ISO dates), and `mine=true` for the current assignee. Dates use UTC at the API boundary. List responses are arrays; frontend pagination is client-side. Exports include the entire staff-visible dataset, not the current UI filters.

Status values: `OPEN`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`. Priority values: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`. Category values: `HARDWARE`, `SOFTWARE`, `NETWORK`, `ACCESS`, `OTHER`. Account roles: `ADMIN`, `SUPPORT`, `EMPLOYEE`.

Validation failures return 400, missing/expired authentication returns 401, access restrictions return 403, missing resources return 404, and stale/duplicate records return 409. Controller errors return a `message` field suitable for displaying in the UI. Security-filter failures can have an empty body.
