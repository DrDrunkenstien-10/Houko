package com.houko.houko.profile;

import java.time.Instant;

public record ProfileResponse(String id, String displayName, String timezone, Instant createdAt) {

	static ProfileResponse from(Profile profile) {
		return new ProfileResponse(profile.getId(), profile.getDisplayName(), profile.getTimezone(),
				profile.getCreatedAt());
	}

}
