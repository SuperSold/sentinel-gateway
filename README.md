# Sentinel Gateway

Sentinel Gateway is a Java 21 and Spring Boot API gateway with user IAM, scoped machine clients, API keys, backend/API registration, request forwarding, rate limiting, audit events, and PostgreSQL persistence.

## What it includes

- User registration and login with BCrypt and JWT access tokens.
- Refresh-token rotation, expiry checks, logout revocation, and SHA-256 token hashes at rest (with temporary legacy-token lookup during transition).
- Admin-only user and gateway catalog management.
- Machine client credentials with one-time secret display, rotation, disablement, scopes, and per-client limits.
- Revocable, expiring API keys stored as BCrypt hashes.
- Registered backend destinations and API routes under `/gateway/{apiName}/...`.
- Required-scope checks, per-client/per-API sliding-window limits, and request audit records.
- PostgreSQL migrations, health/metrics endpoints, Swagger UI, and Docker Compose.

## Run with Docker

1. Copy `.env.example` to `.env` and replace every placeholder with unique random values. `JWT_SECRET` must be Base64 encoded and decode to at least 32 random bytes. Keep `.env` private; it is ignored by Git.
2. Start the service with `docker compose up --build`.
3. The API listens on `http://localhost:8080`. Swagger UI is at `/swagger-ui/index.html`; health is at `/actuator/health`.

The optional bootstrap admin is created only when both bootstrap variables are set. Its password must be at least 16 characters. If the email already exists, the application does not change that account's role or password.

## Run locally

Use Java 21 and PostgreSQL. Create a database, then set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and a strong Base64 `JWT_SECRET` in the process environment. Set `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` to create the first administrator. Run `mvnw.cmd test` on Windows or `./mvnw test` on Linux/macOS, then `mvnw.cmd spring-boot:run` or `./mvnw spring-boot:run`.

Tests use an isolated in-memory H2 database and a test-only signing key. They do not use the development or production database.

## First gateway route

1. Sign in as an administrator using `POST /api/auth/login`.
2. Register a client with the `gateway:read` scope using `POST /api/clients`.
3. Register a backend using `POST /api/admin/backend-services`. Backend URLs must be HTTP(S), contain no user-info/query/fragment, resolve successfully, and resolve only to public addresses unless the hostname is explicitly allowlisted with `GATEWAY_BACKEND_PRIVATE_HOSTS`.
4. Register an API with that backend and the required scope using `POST /api/admin/apis`.
5. Exchange the client ID and secret at `POST /api/auth/client-token`, then call `/gateway/{apiName}/...` with the bearer token. Alternatively create a scoped API key under `/api/clients/{clientId}/keys` and send it in `X-API-Key`.

Client credentials and API keys are managed by administrators. A client secret and API key are returned only at creation or rotation; save them securely. Disabling a client or revoking a key takes effect on the next request. Access tokens expire after 15 minutes.

## Security notes

- The gateway forwards only a small request-header allowlist and never forwards caller authorization, API-key, cookie, host, or hop-by-hop headers. Redirects are disabled, and backend connect/request timeouts and body-size limits are enforced.
- Backend destinations are administrator-configured; request callers cannot supply a URL. Private destinations require an explicit hostname allowlist. In production, keep the allowlist narrow and enforce outbound network policies at the infrastructure layer as well.
- Rate limiting uses a synchronized in-memory sliding window per API/client pair. It is concurrency-safe within one application instance; multi-replica deployments should replace it with a shared store such as Redis.
- Audit records contain method, path (without query string), status, actor, and remote address. Request/response bodies and credentials are never logged.
- Health is public; the remaining Actuator endpoints require authentication. Prometheus metrics are exposed at `/actuator/prometheus`.
- Flyway manages schema changes. Existing installations are baselined at version 1 and receive the additive gateway schema migration. Back up the database before deploying migrations.

See [ARCHITECTURE.md](ARCHITECTURE.md) for component boundaries, data flow, and operational trade-offs.

## Administrator dashboard

A separate React + Vite dashboard is available under frontend/. It uses the existing administrator REST endpoints; the Spring Boot API remains the source of authorization and data.

### Run the dashboard locally

1. Start PostgreSQL and the Spring Boot API as described above (Docker Compose is the easiest option).
2. In a second terminal, run cd frontend, npm install, and npm run dev.
3. Open http://localhost:5173 and sign in with the bootstrap administrator account.

The Vite development server proxies API, health, and OpenAPI requests to http://localhost:8080. Set VITE_API_TARGET if the backend is listening elsewhere. The dashboard keeps access and refresh tokens in browser sessionStorage and clears the session on sign out. For production, serve the built dashboard over HTTPS and configure the hosting/reverse proxy to route /api and /actuator to the Spring Boot service; use an appropriate production session/token storage strategy and deployment security review.

The dashboard provides an overview, route and backend management, machine-client and API-key controls, and recent audit events. It is an administrator console for the current API capabilities, not a frontend for gateway consumers.
