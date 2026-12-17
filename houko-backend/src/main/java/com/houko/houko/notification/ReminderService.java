package com.houko.houko.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.houko.houko.event.UpcomingEvent;
import com.houko.houko.notification.PushDeviceRepository.ReminderDevice;
import com.houko.houko.notification.PushSender.Outcome;
import com.houko.houko.notification.ReminderJobService.DueReminder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Service;

/**
 * Sends the reminders that have come due. Nothing is planned ahead: each run
 * reads the current events, follows and preferences, so changes to any of them
 * need no separate handling.
 */
@Service
class ReminderService {

	private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

	/** Time between runs. */
	static final Duration INTERVAL = Duration.ofMinutes(1);

	/** Small enough that a batch is sent well before its jobs count as stuck. */
	private static final int BATCH_SIZE = 20;

	private final ReminderJobService jobs;

	private final PushSender pushSender;

	private final JsonMapper jsonMapper;

	ReminderService(ReminderJobService jobs, PushSender pushSender, JsonMapper jsonMapper) {
		this.jobs = jobs;
		this.pushSender = pushSender;
		this.jsonMapper = jsonMapper;
	}

	/** What the service worker receives. It formats the time, in the device's own timezone. */
	record Payload(UUID eventId, String title, String competition, Instant startTime) {
	}

	private record Retry(ReminderJob job, List<UUID> goneDeviceIds) {
	}

	void run(Instant now) {
		int stuck = jobs.failStuck();
		if (stuck > 0) {
			log.warn("Gave up on {} reminders interrupted while sending", stuck);
		}
		jobs.scheduleDue(now);

		// Released only at the end, or this run would claim them again straight away.
		List<Retry> retries = new ArrayList<>();
		List<ReminderJob> claimed = jobs.claim(now, BATCH_SIZE);
		while (!claimed.isEmpty()) {
			for (DueReminder reminder : jobs.confirm(claimed, now)) {
				send(reminder, now, retries);
			}
			claimed = jobs.claim(now, BATCH_SIZE);
		}
		retries.forEach(retry -> jobs.release(retry.job(), retry.goneDeviceIds()));
	}

	/** Sends to each of the user's browsers. One success is enough, as a retry would repeat it there. */
	private void send(DueReminder reminder, Instant now, List<Retry> retries) {
		ReminderJob job = reminder.job();
		UpcomingEvent event = reminder.event();
		String payload = jsonMapper
			.writeValueAsString(new Payload(event.id(), event.name(), reminder.competitionName(), event.startTime()));
		String topic = event.id().toString().replace("-", "");
		Duration ttl = Duration.between(now, event.startTime());

		boolean sent = false;
		boolean transientFailure = false;
		List<UUID> gone = new ArrayList<>();
		List<String> errors = new ArrayList<>();
		for (ReminderDevice device : reminder.devices()) {
			PushSender.Result result = pushSender.send(
					new PushSender.Target(device.getEndpoint(), device.getP256dh(), device.getAuth()), payload, topic, ttl);
			sent |= result.outcome() == Outcome.DELIVERED;
			transientFailure |= result.outcome() == Outcome.TRANSIENT;
			if (result.outcome() == Outcome.GONE) {
				gone.add(device.getId());
			}
			if (result.outcome() != Outcome.DELIVERED) {
				errors.add(result.detail());
			}
		}

		Instant nextRun = now.plus(INTERVAL);
		Instant deadline = job.getOffset().dueTime(event.startTime()).plus(ReminderJobService.MAX_DELAY);
		if (!sent && transientFailure && nextRun.isBefore(deadline)) {
			retries.add(new Retry(job, gone));
			return;
		}
		String error = errors.isEmpty() ? null : String.join(", ", errors);
		if (!sent) {
			log.warn("Reminder {} failed: {}", job.getId(), error);
		}
		jobs.finish(job, sent, error, gone);
	}

}
