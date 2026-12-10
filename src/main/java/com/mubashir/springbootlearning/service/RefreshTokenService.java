package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.RefreshToken;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.exception.RefreshTokenExpiredException;
import com.mubashir.springbootlearning.exception.RefreshTokenNotFoundException;
import com.mubashir.springbootlearning.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository) {

        this.refreshTokenRepository = refreshTokenRepository;
    }

    public RefreshToken createRefreshToken(User user) {

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setUser(user);
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        refreshToken.setToken(hashToken(rawToken));
        refreshToken.setPresentedToken(rawToken);
        refreshToken.setExpiryDate(
                LocalDateTime.now().plusDays(7)
        );

        return refreshTokenRepository.save(refreshToken);
    }

    public RefreshToken findByToken(String token) {

        RefreshToken refreshToken = refreshTokenRepository.findByToken(hashToken(token))
                .or(() -> refreshTokenRepository.findByToken(token))
                .orElseThrow(() -> new RefreshTokenNotFoundException("Refresh token not found"));
        refreshToken.setPresentedToken(token);
        return refreshToken;
    }

    public boolean tokenExists(String rawToken) {
        return refreshTokenRepository.findByToken(hashToken(rawToken)).isPresent()
                || refreshTokenRepository.findByToken(rawToken).isPresent();
    }

    private String hashToken(String rawToken) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public RefreshToken verifyExpiration(RefreshToken token) {

        if (token.getExpiryDate().isBefore(LocalDateTime.now())) {

            refreshTokenRepository.delete(token);

            throw new RefreshTokenExpiredException(
                    "Refresh token has expired. Please login again."
            );
        }

        return token;
    }

    @Transactional
    public void deleteToken(RefreshToken token) {
        refreshTokenRepository.delete(token);
        refreshTokenRepository.flush();
    }


    @Transactional
    public void deleteByUser(User user) {

        refreshTokenRepository.deleteByUser(user);
    }

    @Transactional
    public void deleteByToken(String token) {
        RefreshToken refreshToken = findByToken(token);
        refreshTokenRepository.delete(refreshToken);
        refreshTokenRepository.flush();
    }
}
