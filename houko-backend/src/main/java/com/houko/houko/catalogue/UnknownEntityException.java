package com.houko.houko.catalogue;

import java.util.Collection;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 400. A requested team or player doesn't exist or isn't active. */
public class UnknownEntityException extends ErrorResponseException {

	public UnknownEntityException(Collection<UUID> ids) {
		super(HttpStatus.BAD_REQUEST, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Unknown or unsupported teams or players: "
						+ ids.stream().map(UUID::toString).sorted().collect(Collectors.joining(", "))),
				null);
	}

}
