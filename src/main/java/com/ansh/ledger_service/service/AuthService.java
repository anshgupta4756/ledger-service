package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.AuthRequest;
import com.ansh.ledger_service.api.dto.AuthResponse;
import com.ansh.ledger_service.domain.AppUser;
import com.ansh.ledger_service.error.AuthenticationFailedException;
import com.ansh.ledger_service.error.EmailAlreadyRegisteredException;
import com.ansh.ledger_service.error.InvalidRequestException;
import com.ansh.ledger_service.repository.AppUserRepository;
import com.ansh.ledger_service.security.JwtTokenService;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;

	public AuthService(
			AppUserRepository appUserRepository,
			PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService) {
		this.appUserRepository = appUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
	}

	@Transactional
	public AuthResponse register(AuthRequest request) {
		validatePassword(request.password());
		String email = normalizeEmail(request.email());
		if (appUserRepository.findByEmail(email).isPresent()) {
			throw new EmailAlreadyRegisteredException();
		}
		AppUser user;
		try {
			user = appUserRepository.saveAndFlush(
					new AppUser(email, passwordEncoder.encode(request.password()), Instant.now()));
		} catch (DataIntegrityViolationException exception) {
			if (!isUniqueViolation(exception)) {
				throw exception;
			}
			throw new EmailAlreadyRegisteredException();
		}
		return jwtTokenService.issue(user);
	}

	@Transactional(readOnly = true)
	public AuthResponse login(AuthRequest request) {
		validatePassword(request.password());
		AppUser user = appUserRepository.findByEmail(normalizeEmail(request.email()))
				.orElseThrow(AuthenticationFailedException::new);
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new AuthenticationFailedException();
		}
		return jwtTokenService.issue(user);
	}

	private String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private void validatePassword(String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new InvalidRequestException("Password must be no more than 72 UTF-8 bytes.");
		}
	}

	private boolean isUniqueViolation(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
				return true;
			}
		}
		return false;
	}
}
