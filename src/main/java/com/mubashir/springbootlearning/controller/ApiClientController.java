package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.dto.ApiClientRegistrationRequest;
import com.mubashir.springbootlearning.dto.ApiClientRegistrationResponse;
import com.mubashir.springbootlearning.service.ApiClientService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clients")
public class ApiClientController {

    private final ApiClientService apiClientService;

    public ApiClientController(ApiClientService apiClientService) {
        this.apiClientService = apiClientService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiClientRegistrationResponse registerClient(
            @Valid @RequestBody ApiClientRegistrationRequest request) {

        ApiClientService.ApiClientRegistrationResult result =
                apiClientService.registerClient(request.name());

        return new ApiClientRegistrationResponse(
                result.clientId(),
                result.clientSecret(),
                result.name()
        );
    }
}
