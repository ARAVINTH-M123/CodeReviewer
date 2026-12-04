package com.codeinspector.email;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.codeinspector.dto.EmailRequest;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class ThymeleafEmailService implements EmailService {
	private final JavaMailSender mailSender;
	private final TemplateEngine templateEngine;
	private final EmailTemplateBuilder emailTemplateBuilder;

	public ThymeleafEmailService(JavaMailSender mailSender, TemplateEngine templateEngine, EmailTemplateBuilder emailTemplateBuilder) {
		this.mailSender = mailSender;
		this.templateEngine = templateEngine;
		this.emailTemplateBuilder = emailTemplateBuilder;
	}

	@Override
	public String buildReviewSummaryEmail(EmailRequest emailRequest) {
		ReviewEmailModel model = emailTemplateBuilder.buildReviewSummaryModel(emailRequest);
		Context context = new Context();
		context.setVariable("review", model);
		return templateEngine.process("email/review-summary", context);
	}

	@Override
	public void sendReviewSummaryEmail(EmailRequest emailRequest) {
		String htmlContent = buildReviewSummaryEmail(emailRequest);
		try {
			MimeMessage mimeMessage = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, "UTF-8");
			helper.setTo(emailRequest.recipientEmail());
			helper.setSubject("Code Review Summary - " + emailRequest.reviewResult().reviewRequest().repositoryFullName());
			helper.setText(htmlContent, true);
			mailSender.send(mimeMessage);
		} catch (MessagingException exception) {
			throw new IllegalStateException("Failed to send review summary email", exception);
		}
	}
}