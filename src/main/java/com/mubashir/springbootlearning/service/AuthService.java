package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.dto.LoginRequest;
import com.mubashir.springbootlearning.dto.RegisterRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.exception.InvalidCredentialsException;
import com.mubashir.springbootlearning.repository.UserRepository;
import com.mubashir.springbootlearning.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.mubashir.springbootlearning.dto.LoginResponse;
import com.mubashir.springbootlearning.entity.RefreshToken;
import com.mubashir.springbootlearning.dto.RefreshTokenRequest;
import com.mubashir.springbootlearning.dto.RefreshTokenResponse;
import com.mubashir.springbootlearning.exception.EmailAlreadyExistsException;
import com.mubashir.springbootlearning.exception.RefreshTokenExpiredException;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            RefreshTokenService refreshTokenService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.refreshTokenService = refreshTokenService;
    }

    public UserResponse register(RegisterRequest request) {

        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new EmailAlreadyExistsException(
                    "Email is already registered."
            );
        }

        User user = new User();

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");

        User savedUser = userRepository.save(user);

        return new UserResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail()
        );
    }
    public void logout(String refreshToken) {
        refreshTokenService.deleteByToken(refreshToken);
    }

    public LoginResponse login(LoginRequest request) {

        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                    request.getEmail(), request.getPassword()));
        } catch (AuthenticationException exception) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new InvalidCredentialsException("Invalid email or password")
                );

        String accessToken = jwtService.generateToken(user.getEmail());

        refreshTokenService.deleteByUser(user);

        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(user);

        return new LoginResponse(
                accessToken,
                refreshToken.getToken()
        );
    }


    @Transactional(noRollbackFor = RefreshTokenExpiredException.class)
    public RefreshTokenResponse refreshToken(
            RefreshTokenRequest request) {

        RefreshToken oldRefreshToken =
                refreshTokenService.findByToken(
                        request.getRefreshToken()
                );

        refreshTokenService.verifyExpiration(oldRefreshToken);

        User user = oldRefreshToken.getUser();

        String accessToken =
                jwtService.generateToken(user.getEmail());

        refreshTokenService.deleteToken(oldRefreshToken);

        RefreshToken newRefreshToken =
                refreshTokenService.createRefreshToken(user);

        return new RefreshTokenResponse(
                accessToken,
                newRefreshToken.getToken()
        );
    }


}
