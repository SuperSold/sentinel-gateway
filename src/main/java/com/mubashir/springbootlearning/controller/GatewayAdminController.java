package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.service.GatewayCatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Gateway Administration", description = "Register and manage backend services and public API routes")
@SecurityRequirement(name = "bearerAuth")
public class GatewayAdminController {
    private final GatewayCatalogService catalog;
    public GatewayAdminController(GatewayCatalogService catalog) { this.catalog = catalog; }

    @PostMapping("/backend-services")
    @ResponseStatus(HttpStatus.CREATED)
    public GatewayCatalogService.BackendSummary createBackend(@Valid @RequestBody BackendRequest request) {
        return catalog.registerBackend(request.name(), request.baseUrl());
    }

    @GetMapping("/backend-services")
    public List<GatewayCatalogService.BackendSummary> listBackends() { return catalog.listBackends(); }

    @PatchMapping("/backend-services/{id}/enabled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enableBackend(@PathVariable Long id, @Valid @RequestBody EnabledRequest request) { catalog.setBackendEnabled(id, request.enabled()); }

    @PostMapping("/apis")
    @ResponseStatus(HttpStatus.CREATED)
    public GatewayCatalogService.ApiSummary createApi(@Valid @RequestBody ApiRequest request) {
        return catalog.registerApi(request.name(), request.backendServiceId(), request.requiredScope(), request.rateLimitPerMinute());
    }

    @GetMapping("/apis")
    public List<GatewayCatalogService.ApiSummary> listApis() { return catalog.listApis(); }

    @PatchMapping("/apis/{id}/enabled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enableApi(@PathVariable Long id, @Valid @RequestBody EnabledRequest request) { catalog.setApiEnabled(id, request.enabled()); }

    public record BackendRequest(@NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9._ -]{2,100}") String name,
                                 @NotBlank @Size(max = 1000) String baseUrl) {}
    public record ApiRequest(@NotBlank @Pattern(regexp = "[a-z0-9][a-z0-9-]{1,79}") String name,
                             @NotNull @Positive Long backendServiceId,
                             @Pattern(regexp = "[a-z0-9:_-]{2,80}") String requiredScope,
                             @Min(1) @Max(100000) int rateLimitPerMinute) {}
    public record EnabledRequest(@NotNull Boolean enabled) {}
}
