package com.houko.houko.profile;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 404. The profile can lag sign-up until Clerk's user.created webhook arrives. */
public class ProfileNotFoundException extends ErrorResponseException {

	public ProfileNotFoundException() {
		super(HttpStatus.NOT_FOUND, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Profile not found"), null);
	}

}
