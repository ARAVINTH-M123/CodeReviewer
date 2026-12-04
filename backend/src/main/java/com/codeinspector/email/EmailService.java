package com.codeinspector.email;

import com.codeinspector.dto.EmailRequest;

public interface EmailService {
	String buildReviewSummaryEmail(EmailRequest emailRequest);

	void sendReviewSummaryEmail(EmailRequest emailRequest);
}