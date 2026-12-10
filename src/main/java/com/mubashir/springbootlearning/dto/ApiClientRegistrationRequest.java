package com.mubashir.springbootlearning.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import java.util.Set;

public record ApiClientRegistrationRequest(

        @NotBlank(message = "Client name is required")
        @Size(min = 3, max = 100,
                message = "Client name must be between 3 and 100 characters")
        String name,
        @Size(max = 50) Set<@Pattern(regexp = "[a-z0-9:_-]{2,80}", message = "Scope contains unsupported characters") String> scopes

) {}
