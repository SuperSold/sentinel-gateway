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
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid client credentials"));

        if (!client.isEnabled()) {
            throw new IllegalArgumentException("Invalid client credentials");
        }

        if (!passwordEncoder.matches(
                clientSecret,
                client.getSecretHash())) {
            throw new IllegalArgumentException("Invalid client credentials");
        }

        return jwtService.generateClientToken(client.getClientId());
    }

}
