package com.houko.houko.auth.webhook;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The subset of a Clerk user webhook payload that Houko uses. */
@JsonIgnoreProperties(ignoreUnknown = true)
record ClerkWebhookEvent(String type, UserData data) {

	private static final int MAX_DISPLAY_NAME = 150;

	@JsonIgnoreProperties(ignoreUnknown = true)
	record UserData(String id, @JsonProperty("first_name") String firstName,
			@JsonProperty("last_name") String lastName, String username,
			@JsonProperty("updated_at") Long updatedAtMillis) {

		/** Clerk sends updated_at as epoch milliseconds. */
		Instant updatedAt() {
			return (updatedAtMillis == null) ? null : Instant.ofEpochMilli(updatedAtMillis);
		}

		/** "First Last", else the username, else null; cut to the column's 150 chars. */
		String displayName() {
			String name = join(firstName, lastName);
			if (name == null && username != null && !username.isBlank()) {
				name = username.strip();
			}
			return (name == null || name.length() <= MAX_DISPLAY_NAME) ? name : name.substring(0, MAX_DISPLAY_NAME);
		}

		private static String join(String first, String last) {
			String joined = ((first == null ? "" : first.strip()) + " " + (last == null ? "" : last.strip())).strip();
			return joined.isEmpty() ? null : joined;
		}

	}

}
