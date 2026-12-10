package com.mubashir.springbootlearning.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mubashir.springbootlearning.dto.RegisterRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.service.AuthService;
import com.mubashir.springbootlearning.service.ApiClientService;
import com.mubashir.springbootlearning.service.ApiKeyService;
import com.mubashir.springbootlearning.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.mubashir.springbootlearning.security.JwtService;
import com.mubashir.springbootlearning.security.CustomUserDetailsService;
import com.mubashir.springbootlearning.config.SecurityConfig;
import org.springframework.security.authentication.AuthenticationProvider;
import com.mubashir.springbootlearning.exception.EmailAlreadyExistsException;
import com.mubashir.springbootlearning.dto.LoginRequest;
import com.mubashir.springbootlearning.dto.LoginResponse;
import com.mubashir.springbootlearning.exception.InvalidCredentialsException;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;


import org.springframework.context.annotation.Import;


import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.verifyNoInteractions;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private ApiClientService apiClientService;

    @MockitoBean
    private ApiKeyService apiKeyService;

    @MockitoBean
    private AuditLogService auditLogService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private AuthenticationProvider authenticationProvider;


    @Test
    void shouldRejectRegistrationWithInvalidEmail() throws Exception {
        // Arrange: Create a request with an invalid email
        RegisterRequest request = new RegisterRequest();
        request.setName("Peter Parker");
        request.setEmail("not-an-email");
        request.setPassword("StrongPassword123");

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        // Validation should reject the request before the service is called
        verifyNoInteractions(authService);
    }

    @Test
    void shouldReturnUnauthorizedForInvalidLogin() throws Exception {
        // Arrange
        LoginRequest request = new LoginRequest();
        request.setEmail("peter@example.com");
        request.setPassword("wrongPassword");

        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException(
                        "Invalid email or password"
                ));

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        verify(authService).login(any(LoginRequest.class));
    }



    @Test
    void shouldRefreshAccessTokenSuccessfully() throws Exception {
        // Arrange
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("sample-refresh-token");

        RefreshTokenResponse response = new RefreshTokenResponse(
                "new-access-token",
                "new-refresh-token"
        );

        when(authService.refreshToken(any(RefreshTokenRequest.class)))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken")
                        .value("new-access-token"))
                .andExpect(jsonPath("$.refreshToken")
                        .value("new-refresh-token"));

        verify(authService).refreshToken(any(RefreshTokenRequest.class));
    }




    @Test
    void shouldReturnConflictWhenEmailAlreadyExists() throws Exception {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setName("Peter Parker");
        request.setEmail("existing@example.com");
        request.setPassword("StrongPassword123");

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new EmailAlreadyExistsException(
                        "Email is already registered."
                ));

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        verify(authService).register(any(RegisterRequest.class));
    }

    @Test
    void shouldLoginSuccessfully() throws Exception {
        // Arrange
        LoginRequest request = new LoginRequest();
        request.setEmail("peter@example.com");
        request.setPassword("StrongPassword123");

        LoginResponse response = new LoginResponse(
                "sample-access-token",
                "sample-refresh-token"
        );

        when(authService.login(any(LoginRequest.class)))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken")
                        .value("sample-access-token"))
                .andExpect(jsonPath("$.refreshToken")
                        .value("sample-refresh-token"));

        verify(authService).login(any(LoginRequest.class));
    }




    @Test
    void shouldRegisterUserSuccessfully() throws Exception {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setName("Peter Parker");
        request.setEmail("peter-mvc@example.com");
        request.setPassword("StrongPassword123");

        UserResponse response = new UserResponse(
                10L,
                "Peter Parker",
                "peter-mvc@example.com"
        );

        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Peter Parker"))
                .andExpect(jsonPath("$.email")
                        .value("peter-mvc@example.com"));
    }
}
