package com.vidyasetu.auth.service;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class ResendEmailService {
	private final RestClient restClient;
	private final String apiKey;

	public ResendEmailService(@Value("${RESEND_API_KEY:}") String apiKey) {
		this.apiKey = apiKey;
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(5));
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		this.restClient = RestClient.builder().baseUrl("https://api.resend.com")
				.requestFactory(requestFactory).build();
	}

	public void sendPasswordResetEmail(String toEmail, String resetLink) {
		if (apiKey.isBlank()) {
			throw new EmailDeliveryException("RESEND_API_KEY is not configured.");
		}
		Map<String, Object> body = Map.of(
				"from", "Edvanced Academics <support@edvancedacademics.com>",
				"to", List.of(toEmail),
				"subject", "Reset your password",
				"html", "<p>Click the link below to reset your password. "
						+ "This link expires in 5 minutes.</p>"
						+ "<p><a href=\"" + resetLink + "\">Reset password</a></p>"
						+ "<p>If you did not request this, ignore this email.</p>");
		try {
			restClient.post()
					.uri("/emails")
					.headers(headers -> headers.setBearerAuth(apiKey))
					.contentType(MediaType.APPLICATION_JSON)
					.body(body)
					.retrieve()
					.toBodilessEntity();
		} catch (RestClientException exception) {
			throw new EmailDeliveryException("Password reset email delivery failed.", exception);
		}
	}
	public static class EmailDeliveryException extends RuntimeException {
		public EmailDeliveryException(String message) {
			super(message);
		}

		public EmailDeliveryException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
