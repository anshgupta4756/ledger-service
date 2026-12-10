package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.ConcurrencyDemoRequest;
import com.ansh.ledger_service.api.dto.ConcurrencyDemoResponse;
import com.ansh.ledger_service.service.ConcurrencyDemoService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ConcurrencyDemoController {

	private final ConcurrencyDemoService concurrencyDemoService;

	public ConcurrencyDemoController(ConcurrencyDemoService concurrencyDemoService) {
		this.concurrencyDemoService = concurrencyDemoService;
	}

	@PostMapping("/demo/concurrency")
	public ConcurrencyDemoResponse run(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ConcurrencyDemoRequest request) {
		return concurrencyDemoService.run(AuthenticatedUser.id(jwt), request);
	}
}
