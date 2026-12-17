package com.houko.houko.notification;

import jakarta.validation.constraints.NotNull;

/** The three reminder switches, as both request and response. The two timings apply only while push is on. */
record NotificationPreferencesDto(@NotNull Boolean pushEnabled, @NotNull Boolean reminder1hEnabled,
		@NotNull Boolean reminder24hEnabled) {

	static NotificationPreferencesDto from(NotificationPreferences preferences) {
		return new NotificationPreferencesDto(preferences.isPushEnabled(), preferences.isReminder1hEnabled(),
				preferences.isReminder24hEnabled());
	}

}
