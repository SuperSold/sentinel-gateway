package com.mubashir.springbootlearning.dto;

public record ApiClientRegistrationResponse(
        String clientId,
        String clientSecret,
        String name
) {}
