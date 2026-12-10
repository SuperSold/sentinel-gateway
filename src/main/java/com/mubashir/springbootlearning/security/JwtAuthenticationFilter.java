package com.mubashir.springbootlearning.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.mubashir.springbootlearning.service.ApiClientService;
import com.mubashir.springbootlearning.service.ApiKeyService;
import java.util.ArrayList;
import java.util.List;

import java.io.IOException;
import java.time.LocalDateTime;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mubashir.springbootlearning.exception.ErrorResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final ApiClientService apiClientService;
    private final ApiKeyService apiKeyService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService,
            ApiClientService apiClientService,
            ApiKeyService apiKeyService,
            ObjectMapper objectMapper) {

        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.apiClientService = apiClientService;
        this.apiKeyService = apiKeyService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        String requestPath = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (!contextPath.isEmpty() && requestPath.startsWith(contextPath)) requestPath = requestPath.substring(contextPath.length());

        if (requestPath.startsWith("/gateway/") && request.getHeader("X-API-Key") != null
                && (authHeader == null || !authHeader.startsWith("Bearer "))) {
            try {
                ApiKeyService.ApiKeyAuthentication keyAuth = apiKeyService.authenticate(request.getHeader("X-API-Key"));
                var authorities = new ArrayList<org.springframework.security.core.GrantedAuthority>();
                authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_CLIENT"));
                keyAuth.scopes().forEach(scope -> authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("SCOPE_" + scope)));
                var authentication = new UsernamePasswordAuthenticationToken(keyAuth.clientId(), null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception exception) {
                SecurityContextHolder.clearContext();
                writeUnauthorized(response, "Invalid API key");
                return;
            }
        }

        if (SecurityContextHolder.getContext().getAuthentication() != null || authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                String tokenType = jwtService.extractClaims(token).get("token_type", String.class);
                Object principal;
                List<org.springframework.security.core.GrantedAuthority> authorities = new ArrayList<>();

                if ("client".equals(tokenType)) {
                    String clientId = jwtService.extractClientId(token);
                    apiClientService.requireEnabledClient(clientId);
                    principal = clientId;
                    authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_CLIENT"));
                    jwtService.extractScopes(token).forEach(scope -> authorities.add(
                            new org.springframework.security.core.authority.SimpleGrantedAuthority("SCOPE_" + scope)));
                } else {
                    String email = jwtService.extractEmail(token);
                    UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                    principal = userDetails;
                    authorities.addAll(userDetails.getAuthorities());
                }

                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, authorities);

                authentication.setDetails(
                        new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                );

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);
            }
        }
        catch (Exception e) {
            SecurityContextHolder.clearContext();
            writeUnauthorized(response, "Invalid or expired access token");
            return;
        }


        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(LocalDateTime.now(), 401, message, null));
    }
}
