package com.codeinspector.dto;

public record LoginResponse(
		String token,
		String tokenType,
		int expiresInHours,
		UserDto user
) {
}
