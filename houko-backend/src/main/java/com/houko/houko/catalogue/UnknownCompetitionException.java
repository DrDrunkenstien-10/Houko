package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A requested competition doesn't exist or isn't active. */
public class UnknownCompetitionException extends ErrorResponseException {

	public UnknownCompetitionException(Collection<UUID> ids) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Unknown or unsupported competitions: "
						+ ids.stream().map(UUID::toString).sorted().collect(Collectors.joining(", "))),
				null);
	}

}
