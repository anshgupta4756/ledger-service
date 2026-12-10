package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.AccountResponse;
import com.ansh.ledger_service.api.dto.CreateAccountRequest;
import com.ansh.ledger_service.api.dto.LedgerEntryResponse;
import com.ansh.ledger_service.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/accounts")
public class AccountController {

	private final AccountService accountService;

	public AccountController(AccountService accountService) {
		this.accountService = accountService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public AccountResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateAccountRequest request) {
		return accountService.create(request, AuthenticatedUser.id(jwt));
	}

	@GetMapping
	public java.util.List<AccountResponse> list(@AuthenticationPrincipal Jwt jwt) {
		return accountService.list(AuthenticatedUser.id(jwt));
	}

	@GetMapping("/{accountId}")
	public AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable long accountId) {
		return accountService.get(accountId, AuthenticatedUser.id(jwt));
	}

	@GetMapping("/{accountId}/ledger")
	public Page<LedgerEntryResponse> ledger(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable long accountId,
			@PageableDefault(size = 20, sort = {"createdAt", "id"}, direction = Direction.DESC) Pageable pageable) {
		return accountService.ledger(accountId, AuthenticatedUser.id(jwt), pageable);
	}
}
