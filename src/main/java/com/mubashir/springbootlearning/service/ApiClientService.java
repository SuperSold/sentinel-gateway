package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.ApiClient;
import com.mubashir.springbootlearning.repository.ApiClientRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mubashir.springbootlearning.security.JwtService;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import java.util.Set;
import java.util.List;
import com.mubashir.springbootlearning.exception.InvalidClientCredentialsException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class ApiClientService {

    private final ApiClientRepository apiClientRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();
    private final JwtService jwtService;

    public ApiClientService(
            ApiClientRepository apiClientRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService){

        this.apiClientRepository = apiClientRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public ApiClientRegistrationResult registerClient(String name) {
        return registerClient(name, Set.of());
    }

    @Transactional
    public ApiClientRegistrationResult registerClient(String name, Set<String> scopes) {
        scopes = scopes == null ? Set.of() : scopes;
        validateScopes(scopes);

        String clientId = UUID.randomUUID().toString();

        byte[] secretBytes = new byte[32];
        secureRandom.nextBytes(secretBytes);

        String clientSecret = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(secretBytes);

        ApiClient apiClient = new ApiClient();
        apiClient.setClientId(clientId);
        apiClient.setName(name);
        apiClient.setSecretHash(
                passwordEncoder.encode(clientSecret)
        );
        apiClient.setEnabled(true);
        apiClient.setScopes(scopes);

        ApiClient savedClient = apiClientRepository.save(apiClient);

        return new ApiClientRegistrationResult(
                savedClient.getClientId(),
                clientSecret,
                savedClient.getName()
        );
    }

    public record ApiClientRegistrationResult(
            String clientId,
            String clientSecret,
            String name
    ) {}


    public String authenticateClient(String clientId, String clientSecret) {

        ApiClient client = apiClientRepository.findByClientId(clientId)
                .orElseThrow(InvalidClientCredentialsException::new);

        if (!client.isEnabled()) {
            throw new InvalidClientCredentialsException();
        }

        if (!passwordEncoder.matches(
                clientSecret,
                client.getSecretHash())) {
            throw new InvalidClientCredentialsException();
        }

        return jwtService.generateClientToken(client.getClientId(), client.getScopes());
    }

    @Transactional(readOnly = true)
    public ApiClient requireEnabledClient(String clientId) {
        ApiClient client = apiClientRepository.findByClientId(clientId)
                .orElseThrow(InvalidClientCredentialsException::new);
        if (!client.isEnabled()) throw new InvalidClientCredentialsException();
        return client;
    }

    @Transactional(readOnly = true)
    public List<ApiClientSummary> listClients() {
        return apiClientRepository.findAll().stream()
                .map(client -> new ApiClientSummary(client.getClientId(), client.getName(), client.isEnabled(), client.getScopes(), client.getRateLimitPerMinute(), client.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void setClientEnabled(String clientId, boolean enabled) {
        ApiClient client = requireClient(clientId);
        client.setEnabled(enabled);
        apiClientRepository.save(client);
    }

    @Transactional
    public ApiClientRegistrationResult rotateSecret(String clientId) {
        ApiClient client = requireClient(clientId);
        String secret = generateSecret();
        client.setSecretHash(passwordEncoder.encode(secret));
        apiClientRepository.save(client);
        return new ApiClientRegistrationResult(client.getClientId(), secret, client.getName());
    }

    @Transactional
    public void updateClient(String clientId, Set<String> scopes, int rateLimitPerMinute) {
        if (rateLimitPerMinute < 1 || rateLimitPerMinute > 100000) throw new IllegalArgumentException("Client rate limit is out of range");
        validateScopes(scopes);
        ApiClient client = requireClient(clientId);
        client.setScopes(scopes);
        client.setRateLimitPerMinute(rateLimitPerMinute);
        apiClientRepository.save(client);
    }

    private ApiClient requireClient(String clientId) {
        return apiClientRepository.findByClientId(clientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "API client not found"));
    }

    private void validateScopes(Set<String> scopes) {
        if (scopes == null || scopes.size() > 50 || scopes.stream().anyMatch(scope -> scope == null || !scope.matches("[a-z0-9:_-]{2,80}"))) {
            throw new IllegalArgumentException("Client scopes are invalid");
        }
    }

    private String generateSecret() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record ApiClientSummary(String clientId, String name, boolean enabled, Set<String> scopes, int rateLimitPerMinute, java.time.Instant createdAt) {}

}
