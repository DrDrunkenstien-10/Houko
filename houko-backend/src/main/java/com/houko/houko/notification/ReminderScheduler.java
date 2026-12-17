package com.houko.houko.notification;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs reminders every minute. A failed run is logged by Spring, and the next one picks up its work. */
@Component
@ConditionalOnProperty(name = "houko.reminders.scheduling-enabled", matchIfMissing = true)
class ReminderScheduler {

	private final ReminderService reminderService;

	ReminderScheduler(ReminderService reminderService) {
		this.reminderService = reminderService;
	}

	@Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
	void sendDueReminders() {
		reminderService.run(Instant.now());
	}

}
