package com.ansh.ledger_service.error;

import com.ansh.ledger_service.api.dto.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(AccountNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> accountNotFound(AccountNotFoundException exception) {
		return response(HttpStatus.NOT_FOUND, exception.getMessage());
	}

	@ExceptionHandler(InsufficientFundsException.class)
	public ResponseEntity<ApiErrorResponse> insufficientFunds(InsufficientFundsException exception) {
		return response(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
	}

	@ExceptionHandler(IdempotencyConflictException.class)
	public ResponseEntity<ApiErrorResponse> idempotencyConflict(IdempotencyConflictException exception) {
		return response(HttpStatus.CONFLICT, exception.getMessage());
	}

	@ExceptionHandler(EmailAlreadyRegisteredException.class)
	public ResponseEntity<ApiErrorResponse> emailAlreadyRegistered(EmailAlreadyRegisteredException exception) {
		return response(HttpStatus.CONFLICT, exception.getMessage());
	}

	@ExceptionHandler(AuthenticationFailedException.class)
	public ResponseEntity<ApiErrorResponse> authenticationFailed(AuthenticationFailedException exception) {
		return response(HttpStatus.UNAUTHORIZED, exception.getMessage());
	}

	@ExceptionHandler(ConcurrencyDemoBusyException.class)
	public ResponseEntity<ApiErrorResponse> concurrencyDemoBusy(ConcurrencyDemoBusyException exception) {
		return response(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
	}

	@ExceptionHandler(InvalidWebhookSignatureException.class)
	public ResponseEntity<ApiErrorResponse> invalidWebhookSignature(InvalidWebhookSignatureException exception) {
		return response(HttpStatus.UNAUTHORIZED, exception.getMessage());
	}

	@ExceptionHandler(InvalidRequestException.class)
	public ResponseEntity<ApiErrorResponse> invalidRequest(InvalidRequestException exception) {
		return response(HttpStatus.BAD_REQUEST, exception.getMessage());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> invalidBody(MethodArgumentNotValidException exception) {
		FieldError error = exception.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
		String message = error == null ? "Request is invalid." : error.getDefaultMessage();
		return response(HttpStatus.BAD_REQUEST, message);
	}

	@ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
	public ResponseEntity<ApiErrorResponse> invalidInput(Exception exception) {
		return response(HttpStatus.BAD_REQUEST, "Request is invalid.");
	}

	@ExceptionHandler(IllegalStateException.class)
	public ResponseEntity<ApiErrorResponse> internalState(IllegalStateException exception) {
		return response(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed.");
	}

	private ResponseEntity<ApiErrorResponse> response(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(new ApiErrorResponse(message));
	}
}
