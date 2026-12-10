package com.mubashir.springbootlearning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.entity.RefreshToken;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.entity.ApiClient;
import com.mubashir.springbootlearning.entity.ApiDefinition;
import com.mubashir.springbootlearning.entity.BackendService;
import com.mubashir.springbootlearning.repository.ApiClientRepository;
import com.mubashir.springbootlearning.repository.ApiDefinitionRepository;
import com.mubashir.springbootlearning.repository.ApiKeyRepository;
import com.mubashir.springbootlearning.repository.BackendServiceRepository;
import com.mubashir.springbootlearning.repository.RefreshTokenRepository;
import com.mubashir.springbootlearning.repository.UserRepository;
import com.mubashir.springbootlearning.security.JwtService;
import com.mubashir.springbootlearning.service.RefreshTokenService;
import com.mubashir.springbootlearning.service.ApiKeyService;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;
import java.time.LocalDateTime;
import java.util.Set;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static HttpServer backend;
    private static final AtomicReference<String> FORWARDED_AUTHORIZATION = new AtomicReference<>();
    private static final AtomicReference<String> FORWARDED_API_KEY = new AtomicReference<>();
    private static final AtomicReference<String> FORWARDED_CLIENT_ID = new AtomicReference<>();

    @org.junit.jupiter.api.BeforeAll
    static void startBackend() throws Exception {
        backend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        backend.createContext("/echo", exchange -> {
            FORWARDED_AUTHORIZATION.set(exchange.getRequestHeaders().getFirst("Authorization"));
            FORWARDED_API_KEY.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            FORWARDED_CLIENT_ID.set(exchange.getRequestHeaders().getFirst("X-Gateway-Client-Id"));
            String body = "backend-ok:" + exchange.getRequestURI().getRawQuery();
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        backend.start();
    }

    @org.junit.jupiter.api.AfterAll
    static void stopBackend() { if (backend != null) backend.stop(0); }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private ApiClientRepository apiClientRepository;

    @Autowired
    private ApiDefinitionRepository apiDefinitionRepository;

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    @Autowired
    private BackendServiceRepository backendServiceRepository;

    @Autowired
    private ApiKeyService apiKeyService;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        apiDefinitionRepository.deleteAll();
        backendServiceRepository.deleteAll();
        apiKeyRepository.deleteAll();
        apiClientRepository.deleteAll();
        // Delete only the test admin and associated refresh tokens
        userRepository.findByEmail("admin@test.com").ifPresent(admin -> {
            refreshTokenService.deleteByUser(admin);
            userRepository.delete(admin);
        });

        // Delete only the test user and associated refresh tokens
        userRepository.findByEmail("user@test.com").ifPresent(user -> {
            refreshTokenService.deleteByUser(user);
            userRepository.delete(user);
        });

        // Create the test admin
        User admin = new User();
        admin.setName("Test Admin");
        admin.setEmail("admin@test.com");
        admin.setPassword(passwordEncoder.encode("Admin123!"));
        admin.setRole("ADMIN");

        // Create the regular test user
        User user = new User();
        user.setName("Test User");
        user.setEmail("user@test.com");
        user.setPassword(passwordEncoder.encode("User123!"));
        user.setRole("USER");

        userRepository.save(admin);
        userRepository.save(user);

        ApiClient client = new ApiClient();
        client.setClientId("gateway-test-client");
        client.setName("Gateway Test Client");
        client.setSecretHash("not-used-for-token-test");
        client.setScopes(Set.of("gateway:read"));
        client.setRateLimitPerMinute(200);
        apiClientRepository.save(client);

        BackendService backendService = new BackendService();
        backendService.setName("Local test backend");
        backendService.setBaseUrl("http://127.0.0.1:" + backend.getAddress().getPort());
        backendServiceRepository.save(backendService);

        ApiDefinition apiDefinition = new ApiDefinition();
        apiDefinition.setName("echo-api");
        apiDefinition.setBackendService(backendService);
        apiDefinition.setRequiredScope("gateway:read");
        apiDefinition.setRateLimitPerMinute(200);
        apiDefinitionRepository.save(apiDefinition);
    }

    @Test
    void shouldRejectExpiredRefreshToken() throws Exception {
        // Find the test admin created by setUp()
        User admin = userRepository.findByEmail("admin@test.com")
                .orElseThrow();

        // Create a real refresh token in PostgreSQL
        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(admin);

        // Expire the token
        refreshToken.setExpiryDate(LocalDateTime.now().minusMinutes(1));
        refreshTokenRepository.saveAndFlush(refreshToken);

        String tokenValue = refreshToken.getToken();

        // Attempt to use the expired refresh token
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken(tokenValue);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        // Verify the expired token was removed from PostgreSQL
        assertFalse(refreshTokenService.tokenExists(tokenValue));
    }


    @Test
    void shouldRejectDeletedRefreshToken() throws Exception {
        // Find the test admin
        User admin = userRepository.findByEmail("admin@test.com")
                .orElseThrow();

        // Create a real refresh token in PostgreSQL
        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(admin);

        String tokenValue = refreshToken.getToken();

        // Simulate revocation by deleting the refresh token
        refreshTokenRepository.delete(refreshToken);
        refreshTokenRepository.flush();

        // Attempt to use the deleted refresh token
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken(tokenValue);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectMalformedJwtToken() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header(
                                "Authorization",
                                "Bearer this-is-not-a-valid-jwt"
                        ))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRotateRefreshTokenSuccessfully() throws Exception {
        // Find the admin created by setUp()
        User admin = userRepository.findByEmail("admin@test.com")
                .orElseThrow();

        // Create the original refresh token
        RefreshToken oldRefreshToken =
                refreshTokenService.createRefreshToken(admin);

        String oldTokenValue = oldRefreshToken.getToken();

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken(oldTokenValue);

        // Use the original token to request rotation
        String responseBody = mockMvc.perform(
                        post("/api/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Read the replacement refresh token from the response
        RefreshTokenResponse response =
                objectMapper.readValue(
                        responseBody,
                        RefreshTokenResponse.class
                );

        String newTokenValue = response.getRefreshToken();

        // The replacement must be different from the old token
        org.junit.jupiter.api.Assertions.assertNotEquals(
                oldTokenValue,
                newTokenValue
        );

        // The old token must no longer exist in PostgreSQL
        org.junit.jupiter.api.Assertions.assertFalse(
                refreshTokenService.tokenExists(oldTokenValue)
        );

        // The new token must exist in PostgreSQL
        org.junit.jupiter.api.Assertions.assertTrue(
                refreshTokenService.tokenExists(newTokenValue)
        );

        // Reusing the old token must fail
        mockMvc.perform(
                        post("/api/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }


    @Test
    void shouldRejectTokenWhenUserNoLongerExists() throws Exception {
        // Generate a valid token while the admin exists
        String token = jwtService.generateToken("admin@test.com");

        // Find the admin
        User admin = userRepository.findByEmail("admin@test.com")
                .orElseThrow();

        // Remove associated refresh tokens before deleting the admin
        refreshTokenService.deleteByUser(admin);

        // Delete the admin from the database
        userRepository.delete(admin);

        // The JWT must no longer grant access
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectExpiredJwtToken() throws Exception {
        String token = jwtService.generateExpiredToken("admin@test.com");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectUnauthenticatedRequestToUsersEndpoint()
            throws Exception {

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowAdminToAccessUsersEndpoint()
            throws Exception {

        String token = jwtService.generateToken("admin@test.com");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void shouldForbidRegularUserFromAccessingUsersEndpoint()
            throws Exception {

        String token = jwtService.generateToken("user@test.com");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForwardScopedClientRequestWithoutForwardingCredentials() throws Exception {
        FORWARDED_AUTHORIZATION.set(null);
        FORWARDED_API_KEY.set(null);
        String token = jwtService.generateClientToken("gateway-test-client", Set.of("gateway:read"));
        mockMvc.perform(get("/gateway/echo-api/echo?item=42")
                        .header("Authorization", "Bearer " + token)
                        .header("X-API-Key", "should-not-be-forwarded"))
                .andExpect(status().isOk())
                .andExpect(content().string("backend-ok:item=42"))
                .andExpect(header().exists("X-RateLimit-Remaining"));
        org.junit.jupiter.api.Assertions.assertNull(FORWARDED_AUTHORIZATION.get());
        org.junit.jupiter.api.Assertions.assertNull(FORWARDED_API_KEY.get());
        org.junit.jupiter.api.Assertions.assertEquals("gateway-test-client", FORWARDED_CLIENT_ID.get());
    }

    @Test
    void shouldRejectClientWithoutRequiredScope() throws Exception {
        String token = jwtService.generateClientToken("gateway-test-client", Set.of());
        mockMvc.perform(get("/gateway/echo-api/echo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAcceptApiKeyAndRejectItAfterRevocation() throws Exception {
        ApiKeyService.CreatedApiKey key = apiKeyService.create("gateway-test-client", Set.of("gateway:read"), null);
        mockMvc.perform(get("/gateway/echo-api/echo")
                        .header("X-API-Key", key.apiKey()))
                .andExpect(status().isOk());
        apiKeyService.revoke(key.keyId());
        mockMvc.perform(get("/gateway/echo-api/echo")
                        .header("X-API-Key", key.apiKey()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectClientJwtAfterClientIsDisabled() throws Exception {
        ApiClient client = apiClientRepository.findByClientId("gateway-test-client").orElseThrow();
        client.setEnabled(false);
        apiClientRepository.saveAndFlush(client);
        String token = jwtService.generateClientToken("gateway-test-client", Set.of("gateway:read"));
        mockMvc.perform(get("/api/hello").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldStoreOnlyAHashOfRefreshTokens() {
        User user = userRepository.findByEmail("admin@test.com").orElseThrow();
        RefreshToken token = refreshTokenService.createRefreshToken(user);
        String presented = token.getToken();
        org.junit.jupiter.api.Assertions.assertNotEquals(presented, token.getStoredTokenValue());
        org.junit.jupiter.api.Assertions.assertTrue(refreshTokenService.tokenExists(presented));
    }
}
