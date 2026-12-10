# Architecture and operations

## Component flow

`Controller -> Service -> Repository -> PostgreSQL`

- Controllers validate request DTOs, enforce response contracts, and do not expose JPA entities.
- Services own transactions and credential lifecycle rules.
- Spring Security validates user JWTs, client JWTs, and gateway API keys before authorization.
- Refresh tokens are random high-entropy values; only their SHA-256 digests are persisted. Raw legacy tokens are accepted temporarily so existing sessions can refresh or revoke during rollout.
- `GatewayCatalogService` resolves an API name to an enabled backend and its required scope.
- `GatewayController` authorizes the client, applies limits, sanitizes headers, and forwards the request with Java's HTTP client.
- `AuditWebConfig` records request metadata after MVC handling; it does not inspect payloads or authorization headers.

## Gateway request flow

1. A bearer token or `X-API-Key` is authenticated. Client principals must reference an enabled client.
2. The API name must resolve to an enabled registration whose backend is enabled.
3. The principal must carry the API's required scope.
4. A synchronized sliding-window limiter checks the lower of the API and client limits.
5. The destination is revalidated; the request path/query is appended to the registered backend base URL.
6. A small allowlist of request and response headers is copied. Credentials, cookies, host, and hop-by-hop headers are excluded. Redirects are not followed.
7. Audit metadata is persisted without request bodies or secrets.

## Trust boundaries and limitations

- Only administrators can register backend destinations. The URL policy rejects non-HTTP(S) schemes, user-info, query/fragment components, localhost, metadata hosts, and private/loopback/link-local addresses unless the hostname is explicitly allowlisted. It resolves hostnames at registration and request time; infrastructure egress controls remain necessary to reduce DNS-rebinding exposure.
- The gateway buffers at most 2 MiB of request body and 8 MiB of response body. Larger payloads receive a size error. This is deliberate for a small portfolio service; large-file streaming would need a streaming transport.
- Rate limits are process-local. They are safe under concurrent requests in one process but do not coordinate between replicas or survive restart.
- Audit persistence is best effort so a database audit-write error cannot replace the primary HTTP response. Monitor application logs for the generic audit persistence warning.
- JWT access tokens are short lived; disabling a client is checked against PostgreSQL on each request. User role changes are read from the database when the token is used.

## Database and deployment

Flyway V1 represents the original user/auth/client schema; V2 adds client scopes, API keys, backend/API registrations, and audit events. Existing non-empty schemas are baselined at version 1 so V2 can apply without recreating user data. Hibernate validates the migrated schema at startup.

Docker Compose starts PostgreSQL and the gateway with a health dependency. Secrets are supplied through environment variables and should come from a secret manager outside local development. Do not commit `.env` files.

## Main administrative endpoints

| Endpoint | Purpose |
|---|---|
| `/api/clients` | Register and list clients; list responses omit secrets |
| `/api/clients/{clientId}` | Update assigned scopes and client rate limit |
| `/api/clients/{clientId}/rotate-secret` | Replace the client secret; response contains the new secret once |
| `/api/clients/{clientId}/enabled` | Disable or enable a client |
| `/api/clients/{clientId}/keys` | Create/list API key metadata |
| `/api/clients/{clientId}/keys/{keyId}` | Revoke an API key |
| `/api/admin/backend-services` | Register/list backend destinations |
| `/api/admin/apis` | Register/list public gateway API names and required scopes |
| `/api/admin/audit-events` | Read the latest 100 audit events |
