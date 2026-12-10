package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.RefreshToken;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.exception.RefreshTokenExpiredException;
import com.mubashir.springbootlearning.exception.RefreshTokenNotFoundException;
import com.mubashir.springbootlearning.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository) {

        this.refreshTokenRepository = refreshTokenRepository;
    }

    public RefreshToken createRefreshToken(User user) {

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setUser(user);
        refreshToken.setToken(UUID.randomUUID().toString());
        refreshToken.setExpiryDate(
                LocalDateTime.now().plusDays(7)
        );

        return refreshTokenRepository.save(refreshToken);
    }

    public RefreshToken findByToken(String token) {

        return refreshTokenRepository.findByToken(token)
                .orElseThrow(() ->
                        new RefreshTokenNotFoundException(
                                "Refresh token not found"
                        )
                );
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