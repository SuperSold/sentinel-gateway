
package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.dto.RegisterRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.dto.ClientTokenRequest;
import com.mubashir.springbootlearning.dto.ClientTokenResponse;
import com.mubashir.springbootlearning.dto.LoginRequest;
import com.mubashir.springbootlearning.dto.LoginResponse;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;
import com.mubashir.springbootlearning.service.AuthService;
import com.mubashir.springbootlearning.service.ApiClientService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Authentication APIs")
public class AuthController {

    private final AuthService authService;
    private final ApiClientService apiClientService;

    public AuthController(
            AuthService authService,
            ApiClientService apiClientService) {
        this.authService = authService;
        this.apiClientService = apiClientService;
    }

    @Operation(summary = "Register a new user")
    @ApiResponse(responseCode = "200", description = "User registered successfully")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @PostMapping("/register")
    public UserResponse register(
            @Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.getRefreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Authenticate user and generate JWT")
    @ApiResponse(responseCode = "200", description = "Login successful")
    @ApiResponse(responseCode = "401", description = "Invalid credentials")
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Generate a new access token using a refresh token")
    @ApiResponse(responseCode = "200", description = "Access token generated successfully")
    @ApiResponse(responseCode = "401", description = "Invalid or expired refresh token")
    @PostMapping("/refresh")
    public RefreshTokenResponse refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {
        return authService.refreshToken(request);
    }

    @PostMapping("/client-token")
    @ResponseStatus(HttpStatus.OK)
    public ClientTokenResponse authenticateClient(
            @Valid @RequestBody ClientTokenRequest request) {

        String accessToken = apiClientService.authenticateClient(
                request.clientId(),
                request.clientSecret()
        );

        return new ClientTokenResponse(
                accessToken,
                "Bearer",
                900
        );
    }
}
