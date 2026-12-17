package com.houko.houko.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A user's reminder switches. Rows are written only through {@link NotificationPreferencesRepository}'s native queries. */
@Entity
@Table(name = "user_notification_preferences")
class NotificationPreferences {

	@Id
	@Column(name = "user_id", columnDefinition = "text")
	private String userId;

	@Column(name = "push_enabled", nullable = false)
	private boolean pushEnabled;

	@Column(name = "reminder_1h_enabled", nullable = false)
	private boolean reminder1hEnabled;

	@Column(name = "reminder_24h_enabled", nullable = false)
	private boolean reminder24hEnabled;

	protected NotificationPreferences() {
	}

	boolean isPushEnabled() {
		return pushEnabled;
	}

	boolean isReminder1hEnabled() {
		return reminder1hEnabled;
	}

	boolean isReminder24hEnabled() {
		return reminder24hEnabled;
	}

}
