package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.OutboxEventResponse;
import com.ansh.ledger_service.service.OutboxService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OutboxController {

	private final OutboxService outboxService;

	public OutboxController(OutboxService outboxService) {
		this.outboxService = outboxService;
	}

	@GetMapping("/outbox")
	public List<OutboxEventResponse> latest(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "50") int limit) {
		return outboxService.latest(AuthenticatedUser.id(jwt), limit);
	}
}
