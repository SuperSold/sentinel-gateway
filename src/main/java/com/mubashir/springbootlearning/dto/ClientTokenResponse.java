package com.mubashir.springbootlearning.dto;

public record ClientTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {}
