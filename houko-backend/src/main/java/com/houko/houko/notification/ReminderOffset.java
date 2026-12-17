package com.houko.houko.notification;

import java.time.Duration;
import java.time.Instant;

/** The supported reminder timings (PRD 3.5). */
enum ReminderOffset {

	ONE_HOUR(60, "REMINDER_1H"), ONE_DAY(1440, "REMINDER_24H");

	private final int minutes;

	private final String notificationType;

	ReminderOffset(int minutes, String notificationType) {
		this.minutes = minutes;
		this.notificationType = notificationType;
	}

	static ReminderOffset ofMinutes(int minutes) {
		return (minutes == ONE_HOUR.minutes) ? ONE_HOUR : ONE_DAY;
	}

	int minutes() {
		return minutes;
	}

	Duration duration() {
		return Duration.ofMinutes(minutes);
	}

	/** The {@code notification_type} in {@code notification_history}. */
	String notificationType() {
		return notificationType;
	}

	Instant dueTime(Instant eventStart) {
		return eventStart.minus(duration());
	}

	boolean isEnabledFor(PushDeviceRepository.ReminderDevice device) {
		return (this == ONE_HOUR) ? device.getReminder1h() : device.getReminder24h();
	}

}
