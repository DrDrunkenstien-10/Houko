package com.houko.houko.auth;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Clerk settings, bound from {@code houko.clerk.*}. The app refuses to start
 * without an issuer and a webhook secret.
 *
 * @param issuer Clerk Frontend API URL, e.g. {@code https://xyz.clerk.accounts.dev}
 * @param webhookSecret Svix signing secret of the Clerk webhook endpoint ({@code whsec_...})
 * @param authorizedParties allowed frontend origins for the {@code azp} claim; empty skips the check
 */
@ConfigurationProperties("houko.clerk")
public record ClerkProperties(String issuer, String webhookSecret, List<String> authorizedParties) {

	public ClerkProperties {
		if (issuer == null || issuer.isBlank()) {
			throw new IllegalStateException("houko.clerk.issuer (CLERK_ISSUER) must be set");
		}
		if (webhookSecret == null || webhookSecret.isBlank()) {
			throw new IllegalStateException("houko.clerk.webhook-secret (CLERK_WEBHOOK_SECRET) must be set");
		}
		issuer = issuer.endsWith("/") ? issuer.substring(0, issuer.length() - 1) : issuer;
		authorizedParties = (authorizedParties == null) ? List.of()
				: authorizedParties.stream().filter(p -> !p.isBlank()).toList();
	}

}
