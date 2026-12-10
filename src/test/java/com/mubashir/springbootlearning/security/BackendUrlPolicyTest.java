package com.mubashir.springbootlearning.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BackendUrlPolicyTest {
    private final BackendUrlPolicy policy = new BackendUrlPolicy("");

    @Test
    void rejectsNonHttpSchemesAndUrlCredentials() {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("file:///etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("http://user:password@example.com"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("https://example.com/path?redirect=http://127.0.0.1"));
    }

    @Test
    void rejectsLocalAndMetadataDestinationsByDefault() {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("http://localhost:8080"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("http://127.0.0.1:8080"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("http://169.254.169.254/latest/meta-data"));
    }
}
