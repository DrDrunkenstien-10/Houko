package com.houko.houko.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every error from a controller into an RFC 9457 Problem Details response.
 * <p>
 * The base class handles Spring MVC's exceptions and any
 * {@link org.springframework.web.ErrorResponseException}. Module exceptions
 * extend that class and carry their own status and detail, so this handler
 * never depends on a module. Anything else becomes a 500 with no internals.
 * Authentication failures never get here: Spring Security answers them in its
 * filter chain.
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(Exception.class)
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unhandled exception", ex);
		return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
	}

}
