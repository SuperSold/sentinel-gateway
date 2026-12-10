package com.mubashir.springbootlearning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.entity.RefreshToken;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.repository.RefreshTokenRepository;
import com.mubashir.springbootlearning.repository.UserRepository;
import com.mubashir.springbootlearning.security.JwtService;
import com.mubashir.springbootlearning.service.RefreshTokenService;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;
import java.time.LocalDateTime;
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
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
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
        assertFalse(refreshTokenRepository.findByToken(tokenValue).isPresent());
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
                refreshTokenRepository.findByToken(oldTokenValue).isPresent()
        );

        // The new token must exist in PostgreSQL
        org.junit.jupiter.api.Assertions.assertTrue(
                refreshTokenRepository.findByToken(newTokenValue).isPresent()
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
}
