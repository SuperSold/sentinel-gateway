package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.dto.RegisterRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.repository.UserRepository;
import com.mubashir.springbootlearning.security.JwtService;
import com.mubashir.springbootlearning.exception.EmailAlreadyExistsException;
import com.mubashir.springbootlearning.exception.InvalidCredentialsException;
import com.mubashir.springbootlearning.dto.LoginRequest;
import com.mubashir.springbootlearning.dto.LoginResponse;
import com.mubashir.springbootlearning.entity.RefreshToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;
import com.mubashir.springbootlearning.exception.RefreshTokenExpiredException;
import com.mubashir.springbootlearning.exception.RefreshTokenNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.inOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthenticationManager authenticationManager;
    private RefreshTokenService refreshTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        authenticationManager = mock(AuthenticationManager.class);
        refreshTokenService = mock(RefreshTokenService.class);

        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtService,
                authenticationManager,
                refreshTokenService
        );
    }

    @Test
    void shouldThrowExceptionWhenRegisteringDuplicateEmail() {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setName("Peter Parker");
        request.setEmail("tony@gmail.com");
        request.setPassword("myPassword123");

        User existingUser = new User();
        existingUser.setId(1L);
        existingUser.setName("Tony Stark");
        existingUser.setEmail("tony@gmail.com");

        when(userRepository.findByEmail("tony@gmail.com"))
                .thenReturn(Optional.of(existingUser));

        // Act & Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> authService.register(request)
        );

        // Verify that no user was saved
        verify(userRepository, never()).save(any(User.class));

        // Password encoding should not happen either
        verify(passwordEncoder, never()).encode(any(String.class));
    }

    @Test
    void shouldRejectUnknownRefreshToken() {
        // Arrange
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("unknown-refresh-token");

        when(refreshTokenService.findByToken("unknown-refresh-token"))
                .thenThrow(new RefreshTokenNotFoundException(
                        "Refresh token not found"
                ));

        // Act & Assert
        assertThrows(
                RefreshTokenNotFoundException.class,
                () -> authService.refreshToken(request)
        );

        // Verify that no access token was generated
        verifyNoInteractions(jwtService);

        // Expiration checking should never happen
        verify(refreshTokenService, never()).verifyExpiration(any());
    }




    @Test
    void shouldRefreshAccessTokenSuccessfully() {
        // Arrange: Create the user
        User user = new User();
        user.setEmail("test@example.com");
        user.setRole("USER");

        // Existing refresh token
        RefreshToken oldRefreshToken = new RefreshToken();
        oldRefreshToken.setToken("old-refresh-token");
        oldRefreshToken.setUser(user);

        // Replacement refresh token
        RefreshToken newRefreshToken = new RefreshToken();
        newRefreshToken.setToken("new-refresh-token");
        newRefreshToken.setUser(user);

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("old-refresh-token");

        when(refreshTokenService.findByToken("old-refresh-token"))
                .thenReturn(oldRefreshToken);

        when(jwtService.generateToken("test@example.com"))
                .thenReturn("new-access-token");

        when(refreshTokenService.createRefreshToken(user))
                .thenReturn(newRefreshToken);

        // Act
        RefreshTokenResponse response = authService.refreshToken(request);

        // Assert
        assertEquals("new-access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());

        verify(refreshTokenService).deleteToken(oldRefreshToken);
        verify(refreshTokenService).createRefreshToken(user);
    }


    @Test
    void shouldRejectExpiredRefreshToken() {
        // Arrange
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("expired-refresh-token");

        User user = new User();
        user.setId(1L);
        user.setEmail("peter@gmail.com");

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("expired-refresh-token");
        refreshToken.setUser(user);

        when(refreshTokenService.findByToken("expired-refresh-token"))
                .thenReturn(refreshToken);

        doThrow(new RefreshTokenExpiredException(
                "Refresh token has expired"
        )).when(refreshTokenService)
                .verifyExpiration(refreshToken);

        // Act & Assert
        assertThrows(
                RefreshTokenExpiredException.class,
                () -> authService.refreshToken(request)
        );

        // Verify expiration was checked
        verify(refreshTokenService).verifyExpiration(refreshToken);

        // Verify no access token was generated
        verifyNoInteractions(jwtService);
    }



    @Test
    void shouldRejectInvalidLoginCredentials() {
        // Arrange
        LoginRequest request = new LoginRequest();
        request.setEmail("peter@gmail.com");
        request.setPassword("wrongPassword");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenThrow(new BadCredentialsException("Invalid credentials"));

        // Act & Assert
        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        // Tokens must not be generated after authentication fails
        verifyNoInteractions(jwtService);
        verifyNoInteractions(refreshTokenService);

        // The user lookup must not happen either
        verify(userRepository, never()).findByEmail("peter@gmail.com");
    }


    @Test
    void shouldLoginSuccessfully() {
        // Arrange
        LoginRequest request = new LoginRequest();
        request.setEmail("peter@gmail.com");
        request.setPassword("myPassword123");

        User user = new User();
        user.setId(1L);
        user.setName("Peter Parker");
        user.setEmail("peter@gmail.com");

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("sample-refresh-token");
        refreshToken.setUser(user);

        when(userRepository.findByEmail("peter@gmail.com"))
                .thenReturn(Optional.of(user));

        when(jwtService.generateToken("peter@gmail.com"))
                .thenReturn("sample-access-token");

        when(refreshTokenService.createRefreshToken(user))
                .thenReturn(refreshToken);

        // Act
        LoginResponse response = authService.login(request);

        // Assert
        assertEquals("sample-access-token", response.getAccessToken());
        assertEquals("sample-refresh-token", response.getRefreshToken());

        // Verify authentication was attempted
        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );

        // Verify old refresh token is deleted before creating a new one
        var order = inOrder(refreshTokenService);
        order.verify(refreshTokenService).deleteByUser(user);
        order.verify(refreshTokenService).createRefreshToken(user);
    }




    @Test
    void shouldRegisterUserSuccessfully() {
        // Arrange: Prepare the registration request
        RegisterRequest request = new RegisterRequest();
        request.setName("Peter Parker");
        request.setEmail("peter@gmail.com");
        request.setPassword("myPassword123");

        when(userRepository.findByEmail("peter@gmail.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("myPassword123"))
                .thenReturn("hashed-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(10L);
                    return user;
                });

        // Act: Register the user
        UserResponse response = authService.register(request);

        // Assert: Check the response
        assertEquals(10L, response.getId());
        assertEquals("Peter Parker", response.getName());
        assertEquals("peter@gmail.com", response.getEmail());

        // Verify password encoding and saving
        verify(passwordEncoder).encode("myPassword123");

        verify(userRepository).save(argThat(user ->
                user.getName().equals("Peter Parker")
                        && user.getEmail().equals("peter@gmail.com")
                        && user.getPassword().equals("hashed-password")
                        && user.getRole().equals("USER")
        ));
    }
}
