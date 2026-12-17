package com.houko.houko.notification;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. The browser's push subscription can't be used. */
class InvalidPushSubscriptionException extends ErrorResponseException {

	InvalidPushSubscriptionException(String detail) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail), null);
	}

}
