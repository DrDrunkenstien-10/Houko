package com.houko.houko.catalogue;

import java.util.Collection;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A requested sport slug doesn't exist or isn't active. */
public class UnknownSportException extends ErrorResponseException {

	public UnknownSportException(Collection<String> slugs) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Unknown or unsupported sports: " + String.join(", ", slugs)), null);
	}

}
