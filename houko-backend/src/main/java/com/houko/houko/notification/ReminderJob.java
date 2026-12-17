package com.houko.houko.notification;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A reminder for one user, event and offset. Rows are written only through {@link ReminderJobRepository}'s native queries. */
@Entity
@Table(name = "notification_jobs")
class ReminderJob {

	@Id
	private UUID id;

	@Column(name = "user_id", nullable = false, columnDefinition = "text")
	private String userId;

	@Column(name = "event_id", nullable = false)
	private UUID eventId;

	@Column(name = "reminder_offset_minutes", nullable = false)
	private int offsetMinutes;

	protected ReminderJob() {
	}

	UUID getId() {
		return id;
	}

	String getUserId() {
		return userId;
	}

	UUID getEventId() {
		return eventId;
	}

	ReminderOffset getOffset() {
		return ReminderOffset.ofMinutes(offsetMinutes);
	}

}
