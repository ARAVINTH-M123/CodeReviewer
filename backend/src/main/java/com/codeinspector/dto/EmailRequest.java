package com.codeinspector.dto;

public record EmailRequest(
		String recipientEmail,
		ReviewResult reviewResult
) {
}