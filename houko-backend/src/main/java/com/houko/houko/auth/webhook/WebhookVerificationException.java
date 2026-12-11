package com.houko.houko.auth.webhook;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A webhook whose signature, timestamp or payload is not acceptable. */
class WebhookVerificationException extends ErrorResponseException {

	WebhookVerificationException(String message) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message), null);
	}

}
