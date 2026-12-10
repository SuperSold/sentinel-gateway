ALTER TABLE api_clients ADD COLUMN rate_limit_per_minute INTEGER NOT NULL DEFAULT 60;

CREATE TABLE api_client_scopes (
    api_client_id BIGINT NOT NULL REFERENCES api_clients(id) ON DELETE CASCADE,
    scope VARCHAR(80) NOT NULL,
    PRIMARY KEY (api_client_id, scope)
);

CREATE TABLE api_keys (
    id BIGSERIAL PRIMARY KEY,
    key_id VARCHAR(32) NOT NULL UNIQUE,
    secret_hash VARCHAR(255) NOT NULL,
    api_client_id BIGINT NOT NULL REFERENCES api_clients(id),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    expires_at TIMESTAMP WITH TIME ZONE,
    last_used_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE api_key_scopes (
    api_key_id BIGINT NOT NULL REFERENCES api_keys(id) ON DELETE CASCADE,
    scope VARCHAR(80) NOT NULL,
    PRIMARY KEY (api_key_id, scope)
);

CREATE TABLE backend_services (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    base_url VARCHAR(1000) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE api_definitions (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    backend_service_id BIGINT NOT NULL REFERENCES backend_services(id),
    required_scope VARCHAR(80),
    rate_limit_per_minute INTEGER NOT NULL DEFAULT 120,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE audit_events (
    id BIGSERIAL PRIMARY KEY,
    method VARCHAR(12) NOT NULL,
    path VARCHAR(512) NOT NULL,
    status_code INTEGER NOT NULL,
    actor_type VARCHAR(16),
    actor_id VARCHAR(100),
    remote_address VARCHAR(64),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_audit_occurred_at ON audit_events (occurred_at DESC);
CREATE INDEX idx_api_keys_client ON api_keys (api_client_id);
