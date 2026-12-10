package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.AuditResponse;
import com.ansh.ledger_service.service.AuditService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditController {

	private final AuditService auditService;

	public AuditController(AuditService auditService) {
		this.auditService = auditService;
	}

	@GetMapping("/audit")
	public AuditResponse audit(@AuthenticationPrincipal Jwt jwt) {
		return auditService.audit(AuthenticatedUser.id(jwt));
	}
}
