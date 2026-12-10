package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.ApiDefinition;
import com.mubashir.springbootlearning.entity.BackendService;
import com.mubashir.springbootlearning.repository.ApiDefinitionRepository;
import com.mubashir.springbootlearning.repository.BackendServiceRepository;
import com.mubashir.springbootlearning.security.BackendUrlPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class GatewayCatalogService {
    private final BackendServiceRepository backendRepository;
    private final ApiDefinitionRepository apiRepository;
    private final BackendUrlPolicy urlPolicy;

    public GatewayCatalogService(BackendServiceRepository backendRepository, ApiDefinitionRepository apiRepository, BackendUrlPolicy urlPolicy) {
        this.backendRepository = backendRepository;
        this.apiRepository = apiRepository;
        this.urlPolicy = urlPolicy;
    }

    @Transactional
    public BackendSummary registerBackend(String name, String baseUrl) {
        urlPolicy.validate(baseUrl);
        if (backendRepository.existsByName(name.trim())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Backend service name already exists");
        BackendService service = new BackendService();
        service.setName(name.trim());
        service.setBaseUrl(baseUrl.replaceAll("/+$", ""));
        return toSummary(backendRepository.save(service));
    }

    @Transactional(readOnly = true)
    public List<BackendSummary> listBackends() { return backendRepository.findAll().stream().map(this::toSummary).toList(); }

    @Transactional
    public ApiSummary registerApi(String name, Long backendId, String scope, int rateLimitPerMinute) {
        if (apiRepository.existsByName(name.trim())) throw new ResponseStatusException(HttpStatus.CONFLICT, "API name already exists");
        BackendService backend = backendRepository.findById(backendId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Backend service not found"));
        ApiDefinition api = new ApiDefinition();
        api.setName(name.trim());
        api.setBackendService(backend);
        api.setRequiredScope(scope == null || scope.isBlank() ? "gateway:read" : scope);
        api.setRateLimitPerMinute(rateLimitPerMinute);
        return toSummary(apiRepository.save(api));
    }

    @Transactional(readOnly = true)
    public List<ApiSummary> listApis() { return apiRepository.findAll().stream().map(this::toSummary).toList(); }

    @Transactional
    public void setApiEnabled(Long id, boolean enabled) {
        ApiDefinition api = apiRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "API registration not found"));
        api.setEnabled(enabled);
    }

    @Transactional
    public void setBackendEnabled(Long id, boolean enabled) {
        BackendService backend = backendRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Backend service not found"));
        backend.setEnabled(enabled);
    }

    @Transactional(readOnly = true)
    public ApiDefinition requireApi(String name) {
        ApiDefinition api = apiRepository.findByNameAndEnabledTrue(name)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "API not found"));
        if (!api.getBackendService().isEnabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "API backend is disabled");
        return api;
    }

    private BackendSummary toSummary(BackendService service) { return new BackendSummary(service.getId(), service.getName(), service.getBaseUrl(), service.isEnabled(), service.getCreatedAt()); }
    private ApiSummary toSummary(ApiDefinition api) { return new ApiSummary(api.getId(), api.getName(), api.getBackendService().getId(), api.getBackendService().getName(), api.getRequiredScope(), api.getRateLimitPerMinute(), api.isEnabled(), api.getCreatedAt()); }

    public record BackendSummary(Long id, String name, String baseUrl, boolean enabled, java.time.Instant createdAt) {}
    public record ApiSummary(Long id, String name, Long backendServiceId, String backendServiceName, String requiredScope, int rateLimitPerMinute, boolean enabled, java.time.Instant createdAt) {}
}
