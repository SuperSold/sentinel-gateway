package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.service.AuditLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/audit-events")
@Tag(name = "Audit", description = "Recent request audit events")
@SecurityRequirement(name = "bearerAuth")
public class AuditController {
    private final AuditLogService service;
    public AuditController(AuditLogService service) { this.service = service; }
    @GetMapping public List<AuditLogService.AuditSummary> recent() { return service.recent(); }
}
