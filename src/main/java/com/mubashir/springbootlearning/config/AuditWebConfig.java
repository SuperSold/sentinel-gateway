package com.mubashir.springbootlearning.config;

import com.mubashir.springbootlearning.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableScheduling
public class AuditWebConfig implements WebMvcConfigurer {
    private final AuditLogService auditLogService;
    public AuditWebConfig(AuditLogService auditLogService) { this.auditLogService = auditLogService; }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(new AuditInterceptor(auditLogService)).addPathPatterns("/api/**", "/gateway/**"); }

    private static final class AuditInterceptor implements HandlerInterceptor {
        private final AuditLogService service;
        private AuditInterceptor(AuditLogService service) { this.service = service; }
        @Override public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String actorType = "anonymous";
            String actorId = null;
            if (authentication != null && authentication.isAuthenticated()) {
                actorId = authentication.getName();
                actorType = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CLIENT")) ? "client" : "user";
            }
            service.record(request.getMethod(), request.getRequestURI(), response.getStatus(), actorType, actorId, request.getRemoteAddr());
        }
    }
}
