package com.ansh.ledger_service.api.dto;

public record AuthResponse(String token, long userId, String email) {
}
