package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.dto.ApiClientRegistrationRequest;
import com.mubashir.springbootlearning.dto.ApiClientRegistrationResponse;
import com.mubashir.springbootlearning.service.ApiClientService;
import com.mubashir.springbootlearning.service.ApiKeyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/clients")
@Tag(name = "API Clients", description = "Machine client credentials, scopes, and API keys")
@SecurityRequirement(name = "bearerAuth")
public class ApiClientController {

    private final ApiClientService apiClientService;
    private final ApiKeyService apiKeyService;

    public ApiClientController(ApiClientService apiClientService, ApiKeyService apiKeyService) {
        this.apiClientService = apiClientService;
        this.apiKeyService = apiKeyService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiClientRegistrationResponse registerClient(
            @Valid @RequestBody ApiClientRegistrationRequest request) {

        ApiClientService.ApiClientRegistrationResult result =
                apiClientService.registerClient(request.name(), request.scopes());

        return new ApiClientRegistrationResponse(
                result.clientId(),
                result.clientSecret(),
                result.name()
        );
    }

    @GetMapping
    public java.util.List<ApiClientService.ApiClientSummary> listClients() {
        return apiClientService.listClients();
    }

    @PutMapping("/{clientId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateClient(@PathVariable String clientId, @Valid @RequestBody ClientUpdateRequest request) {
        apiClientService.updateClient(clientId, request.scopes(), request.rateLimitPerMinute());
    }

    @PostMapping("/{clientId}/rotate-secret")
    public ApiClientRegistrationResponse rotateSecret(@PathVariable String clientId) {
        var result = apiClientService.rotateSecret(clientId);
        return new ApiClientRegistrationResponse(result.clientId(), result.clientSecret(), result.name());
    }

    @PatchMapping("/{clientId}/enabled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setEnabled(@PathVariable String clientId, @Valid @RequestBody ClientEnabledRequest request) {
        apiClientService.setClientEnabled(clientId, request.enabled());
    }

    @PostMapping("/{clientId}/keys")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeyService.CreatedApiKey createKey(@PathVariable String clientId, @Valid @RequestBody ApiKeyCreateRequest request) {
        return apiKeyService.create(clientId, request.scopes(), request.expiresAt());
    }

    @GetMapping("/{clientId}/keys")
    public java.util.List<ApiKeyService.ApiKeySummary> listKeys(@PathVariable String clientId) { return apiKeyService.list(clientId); }

    @DeleteMapping("/{clientId}/keys/{keyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeKey(@PathVariable String clientId, @PathVariable String keyId) { apiKeyService.revoke(clientId, keyId); }

    public record ClientUpdateRequest(
            @jakarta.validation.constraints.NotNull java.util.Set<@jakarta.validation.constraints.Pattern(regexp = "[a-z0-9:_-]{2,80}") String> scopes,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(100000) int rateLimitPerMinute) {}

    public record ClientEnabledRequest(@jakarta.validation.constraints.NotNull Boolean enabled) {}

    public record ApiKeyCreateRequest(
            java.util.Set<@jakarta.validation.constraints.Pattern(regexp = "[a-z0-9:_-]{2,80}") String> scopes,
            @jakarta.validation.constraints.Future java.time.Instant expiresAt) {}
}
