package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.ApiClient;
import com.mubashir.springbootlearning.entity.ApiKey;
import com.mubashir.springbootlearning.exception.InvalidClientCredentialsException;
import com.mubashir.springbootlearning.repository.ApiKeyRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Set;
import java.util.List;

@Service
public class ApiKeyService {
    private final ApiKeyRepository repository;
    private final ApiClientService clientService;
    private final PasswordEncoder encoder;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyService(ApiKeyRepository repository, ApiClientService clientService, PasswordEncoder encoder) {
        this.repository = repository;
        this.clientService = clientService;
        this.encoder = encoder;
    }

    @Transactional
    public CreatedApiKey create(String clientId, Set<String> scopes, Instant expiresAt) {
        ApiClient client = clientService.requireEnabledClient(clientId);
        Set<String> requested = scopes == null ? client.getScopes() : Set.copyOf(scopes);
        if (requested.size() > 50 || requested.stream().anyMatch(scope -> !scope.matches("[a-z0-9:_-]{2,80}"))) throw new IllegalArgumentException("API key scopes are invalid");
        if (!client.getScopes().containsAll(requested)) throw new IllegalArgumentException("API key scopes must be assigned to the client");
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) throw new IllegalArgumentException("Expiry must be in the future");
        String keyId = randomToken(12);
        String secret = randomToken(32);
        ApiKey key = new ApiKey();
        key.setKeyId(keyId);
        key.setSecretHash(encoder.encode(secret));
        key.setClient(client);
        key.setScopes(requested);
        key.setExpiresAt(expiresAt);
        repository.save(key);
        return new CreatedApiKey(keyId, keyId + "." + secret, clientId, requested, expiresAt);
    }

    @Transactional
    public ApiKeyAuthentication authenticate(String presentedKey) {
        if (presentedKey == null || presentedKey.length() > 128) throw new InvalidClientCredentialsException();
        int separator = presentedKey.indexOf('.');
        if (separator < 1 || separator == presentedKey.length() - 1) throw new InvalidClientCredentialsException();
        String keyId = presentedKey.substring(0, separator);
        String secret = presentedKey.substring(separator + 1);
        ApiKey key = repository.findByKeyId(keyId).orElseThrow(InvalidClientCredentialsException::new);
        if (!key.isEnabled() || (key.getExpiresAt() != null && !key.getExpiresAt().isAfter(Instant.now())) || !encoder.matches(secret, key.getSecretHash())) {
            throw new InvalidClientCredentialsException();
        }
        ApiClient client = clientService.requireEnabledClient(key.getClient().getClientId());
        Set<String> effectiveScopes = key.getScopes().stream().filter(client.getScopes()::contains).collect(java.util.stream.Collectors.toUnmodifiableSet());
        key.setLastUsedAt(Instant.now());
        return new ApiKeyAuthentication(client.getClientId(), effectiveScopes);
    }

    @Transactional(readOnly = true)
    public List<ApiKeySummary> list(String clientId) {
        return repository.findByClientClientId(clientId).stream()
                .map(k -> new ApiKeySummary(k.getKeyId(), clientId, k.getScopes(), k.isEnabled(), k.getExpiresAt(), k.getLastUsedAt(), k.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void revoke(String keyId) {
        ApiKey key = repository.findByKeyId(keyId).orElseThrow(InvalidClientCredentialsException::new);
        key.setEnabled(false);
    }

    @Transactional
    public void revoke(String clientId, String keyId) {
        ApiKey key = repository.findByKeyId(keyId).orElseThrow(InvalidClientCredentialsException::new);
        if (!key.getClient().getClientId().equals(clientId)) throw new InvalidClientCredentialsException();
        key.setEnabled(false);
    }

    private String randomToken(int bytes) {
        byte[] value = new byte[bytes];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    public record CreatedApiKey(String keyId, String apiKey, String clientId, Set<String> scopes, Instant expiresAt) {}
    public record ApiKeyAuthentication(String clientId, Set<String> scopes) {}
    public record ApiKeySummary(String keyId, String clientId, Set<String> scopes, boolean enabled, Instant expiresAt, Instant lastUsedAt, Instant createdAt) {}
}
