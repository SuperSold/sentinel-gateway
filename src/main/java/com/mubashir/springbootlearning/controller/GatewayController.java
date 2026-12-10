package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.entity.ApiDefinition;
import com.mubashir.springbootlearning.security.BackendUrlPolicy;
import com.mubashir.springbootlearning.service.ApiClientService;
import com.mubashir.springbootlearning.service.ClientRateLimiter;
import com.mubashir.springbootlearning.service.GatewayCatalogService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.net.URLDecoder;
import java.util.Enumeration;
import java.util.Set;
import java.util.Locale;

@Controller
@Tag(name = "Gateway", description = "Scoped machine-to-machine API forwarding")
public class GatewayController {
    private static final int MAX_REQUEST_BYTES = 2 * 1024 * 1024;
    private static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;
    private static final Set<String> METHODS = Set.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    private static final Set<String> REQUEST_HEADERS = Set.of("accept", "content-type", "if-match", "if-none-match", "if-modified-since", "if-unmodified-since", "range", "user-agent");
    private static final Set<String> RESPONSE_HEADERS = Set.of("content-type", "cache-control", "etag", "last-modified", "content-language", "content-disposition", "accept-ranges");
    private final GatewayCatalogService catalog;
    private final ApiClientService clients;
    private final ClientRateLimiter rateLimiter;
    private final BackendUrlPolicy urlPolicy;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();

    public GatewayController(GatewayCatalogService catalog, ApiClientService clients, ClientRateLimiter rateLimiter, BackendUrlPolicy urlPolicy) {
        this.catalog = catalog;
        this.clients = clients;
        this.rateLimiter = rateLimiter;
        this.urlPolicy = urlPolicy;
    }

    @RequestMapping("/gateway/{apiName}/**")
    @Operation(summary = "Forward a request to a registered backend", security = {
            @SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "apiKeyAuth")
    })
    @ResponseBody
    public ResponseEntity<byte[]> forward(@PathVariable String apiName, HttpServletRequest request, Authentication authentication) throws IOException {
        if (authentication == null || !authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CLIENT"))) {
            throw new AccessDeniedException("Client authentication is required");
        }
        ApiDefinition api = catalog.requireApi(apiName);
        String requiredScope = api.getRequiredScope();
        if (requiredScope != null && !requiredScope.isBlank() && authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("SCOPE_" + requiredScope))) {
            throw new AccessDeniedException("Client does not have the required API scope");
        }
        String clientId = authentication.getName();
        int limit = Math.min(api.getRateLimitPerMinute(), clients.requireEnabledClient(clientId).getRateLimitPerMinute());
        ClientRateLimiter.Decision decision = rateLimiter.tryAcquire(api.getId() + ":" + clientId, limit);
        if (!decision.allowed()) throw new com.mubashir.springbootlearning.exception.RateLimitExceededException(decision.retryAfterSeconds());

        String method = request.getMethod().toUpperCase(Locale.ROOT);
        if (!METHODS.contains(method)) throw new ResponseStatusException(HttpStatus.METHOD_NOT_ALLOWED);
        String suffix = forwardedSuffix(request, apiName);
        String query = request.getQueryString() == null ? "" : "?" + request.getQueryString();
        URI base = urlPolicy.validate(api.getBackendService().getBaseUrl());
        URI target = URI.create(base.toASCIIString().replaceAll("/+$", "") + suffix + query);

        byte[] body = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
        if (body.length > MAX_REQUEST_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        HttpRequest.Builder builder = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(15));
        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            if (REQUEST_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                Enumeration<String> values = request.getHeaders(name);
                while (values.hasMoreElements()) builder.header(name, values.nextElement());
            }
        }
        String principalScopes = authentication.getAuthorities().stream().map(a -> a.getAuthority())
                .filter(a -> a.startsWith("SCOPE_")).map(a -> a.substring(6)).sorted().collect(java.util.stream.Collectors.joining(","));
        builder.header("X-Gateway-Client-Id", clientId);
        builder.header("X-Gateway-Scopes", principalScopes);
        builder.method(method, body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));

        try {
            HttpResponse<java.io.InputStream> upstream = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            byte[] responseBody;
            try (var stream = upstream.body()) { responseBody = stream.readNBytes(MAX_RESPONSE_BYTES + 1); }
            if (responseBody.length > MAX_RESPONSE_BYTES) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Backend response exceeded the gateway limit");
            HttpHeaders headers = new HttpHeaders();
            upstream.headers().map().forEach((name, values) -> {
                if (RESPONSE_HEADERS.contains(name.toLowerCase(Locale.ROOT))) values.forEach(value -> headers.add(name, value));
            });
            headers.set("X-RateLimit-Remaining", Integer.toString(decision.remaining()));
            headers.set("X-RateLimit-Limit", Integer.toString(limit));
            return new ResponseEntity<>(responseBody, headers, HttpStatus.valueOf(upstream.statusCode()));
        } catch (HttpTimeoutException e) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Backend request timed out");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Backend request was interrupted");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Backend request failed");
        }
    }

    private String forwardedSuffix(HttpServletRequest request, String apiName) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (!context.isEmpty() && uri.startsWith(context)) uri = uri.substring(context.length());
        String prefix = "/gateway/" + apiName;
        if (!uri.startsWith(prefix)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String suffix = uri.substring(prefix.length());
        try {
            String decoded = URLDecoder.decode(suffix.replace("+", "%2B"), StandardCharsets.UTF_8);
            String lowered = decoded.toLowerCase(Locale.ROOT);
            String rawLowered = suffix.toLowerCase(Locale.ROOT);
            if (lowered.contains("%25") || lowered.contains("%2f") || lowered.contains("%5c")
                    || rawLowered.contains("%25") || rawLowered.contains("%2f") || rawLowered.contains("%5c")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Encoded path separators are not allowed");
            }
            for (String segment : decoded.split("/")) if (segment.equals(".") || segment.equals("..")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid path");
            if (decoded.indexOf('\\') >= 0 || decoded.chars().anyMatch(Character::isISOControl)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid path");
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid path");
        }
        return suffix.isBlank() ? "/" : suffix;
    }
}
