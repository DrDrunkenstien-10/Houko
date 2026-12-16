package com.houko.houko.preference;

import java.util.Collection;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A user may follow only teams and players in the sports they selected. */
class EntityOutsideSelectedSportsException extends ErrorResponseException {

	EntityOutsideSelectedSportsException(Collection<String> entityNames) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"These teams or players are not in your selected sports: " + String.join(", ", entityNames)),
				null);
	}

}
