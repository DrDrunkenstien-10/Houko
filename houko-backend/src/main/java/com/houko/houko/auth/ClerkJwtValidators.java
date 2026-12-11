package com.houko.houko.auth;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

/** Validation rules for Clerk session tokens, shared by the app and its tests. */
public final class ClerkJwtValidators {

	private ClerkJwtValidators() {
	}

	/**
	 * Checks {@code exp}, {@code nbf} and {@code iss}, plus {@code azp} against the
	 * authorized parties when any are configured, as Clerk recommends.
	 */
	public static OAuth2TokenValidator<Jwt> create(ClerkProperties properties) {
		OAuth2TokenValidator<Jwt> authorizedParty = jwt -> {
			String azp = jwt.getClaimAsString("azp");
			if (properties.authorizedParties().isEmpty() || azp == null
					|| properties.authorizedParties().contains(azp)) {
				return OAuth2TokenValidatorResult.success();
			}
			return OAuth2TokenValidatorResult
				.failure(new OAuth2Error("invalid_token", "The azp claim is not an authorized party", null));
		};
		return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(properties.issuer()),
				authorizedParty);
	}

}
