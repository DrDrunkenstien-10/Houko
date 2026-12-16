package com.houko.houko.preference;

import java.util.Collection;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A user may follow only competitions in the sports they selected. */
class CompetitionOutsideSelectedSportsException extends ErrorResponseException {

	CompetitionOutsideSelectedSportsException(Collection<String> competitionNames) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"These competitions are not in your selected sports: " + String.join(", ", competitionNames)),
				null);
	}

}
