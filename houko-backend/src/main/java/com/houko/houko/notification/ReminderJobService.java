package com.houko.houko.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.houko.houko.catalogue.CatalogueService;
import com.houko.houko.catalogue.CompetitionResponse;
import com.houko.houko.event.EventService;
import com.houko.houko.event.UpcomingEvent;
import com.houko.houko.notification.PushDeviceRepository.ReminderDevice;
import com.houko.houko.preference.FollowerService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The database side of reminders: who is due one, and what became of it. Each
 * method is one short transaction, so nothing is locked while sending.
 */
@Service
class ReminderJobService {

	/** How late a reminder may still go out, e.g. after a restart. */
	static final Duration MAX_DELAY = Duration.ofMinutes(30);

	/** What a competition's followers are reminded of: not practice sessions, nor whole tournaments. */
	private static final Set<String> COMPETITION_TYPES = Set.of("MATCH", "QUALIFYING", "SPRINT", "RACE", "ROUND");

	/** What a participant's followers are reminded of: the above, and the participant's own chess games. */
	private static final Set<String> PARTICIPANT_TYPES = Set.of("MATCH", "QUALIFYING", "SPRINT", "RACE", "ROUND",
			"GAME");

	private final ReminderJobRepository jobRepository;

	private final PushDeviceRepository deviceRepository;

	private final EventService eventService;

	private final FollowerService followerService;

	private final CatalogueService catalogueService;

	ReminderJobService(ReminderJobRepository jobRepository, PushDeviceRepository deviceRepository,
			EventService eventService, FollowerService followerService, CatalogueService catalogueService) {
		this.jobRepository = jobRepository;
		this.deviceRepository = deviceRepository;
		this.eventService = eventService;
		this.followerService = followerService;
		this.catalogueService = catalogueService;
	}

	/** A claimed reminder that passed the final check. */
	record DueReminder(ReminderJob job, UpcomingEvent event, String competitionName, List<ReminderDevice> devices) {
	}

	/** Creates a pending job for every reminder that has come due within the last {@link #MAX_DELAY}. */
	@Transactional
	void scheduleDue(Instant now) {
		for (ReminderOffset offset : ReminderOffset.values()) {
			Instant latestStart = now.plus(offset.duration());
			for (UpcomingEvent event : eventService.findUpcomingStarting(latestStart.minus(MAX_DELAY), latestStart,
					PARTICIPANT_TYPES)) {
				Set<String> followers = followers(event);
				if (!followers.isEmpty()) {
					jobRepository.schedule(event.id(), offset.minutes(), offset.dueTime(event.startTime()), followers);
				}
			}
		}
	}

	/** Takes up to {@code limit} due jobs, so that no other run sends them. */
	@Transactional
	List<ReminderJob> claim(Instant now, int limit) {
		List<ReminderJob> jobs = jobRepository.lockDue(now, limit);
		if (!jobs.isEmpty()) {
			jobRepository.setStatus(ids(jobs), "PROCESSING");
		}
		return jobs;
	}

	/**
	 * Checks claimed jobs against the latest event, follows and preferences.
	 * Cancels those that no longer apply and returns the rest, ready to send.
	 */
	@Transactional
	List<DueReminder> confirm(List<ReminderJob> jobs, Instant now) {
		Map<UUID, UpcomingEvent> events = eventService
			.findUpcoming(jobs.stream().map(ReminderJob::getEventId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(UpcomingEvent::id, Function.identity()));
		Map<UUID, Set<String>> followers = events.values()
			.stream()
			.collect(Collectors.toMap(UpcomingEvent::id, this::followers));
		Map<UUID, String> competitionNames = catalogueService
			.findCompetitions(events.values().stream().map(UpcomingEvent::competitionId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(CompetitionResponse::id, CompetitionResponse::name));
		Map<String, List<ReminderDevice>> devices = deviceRepository
			.findReminderDevices(jobs.stream().map(ReminderJob::getUserId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.groupingBy(ReminderDevice::getUserId));

		List<DueReminder> due = jobs.stream()
			.filter(job -> events.containsKey(job.getEventId()))
			.filter(job -> isDue(job.getOffset().dueTime(events.get(job.getEventId()).startTime()), now))
			.filter(job -> followers.get(job.getEventId()).contains(job.getUserId()))
			.map(job -> {
				UpcomingEvent event = events.get(job.getEventId());
				return new DueReminder(job, event, competitionNames.get(event.competitionId()),
						devices.getOrDefault(job.getUserId(), List.of())
							.stream()
							.filter(job.getOffset()::isEnabledFor)
							.toList());
			})
			.filter(reminder -> !reminder.devices().isEmpty())
			.toList();

		Set<UUID> cancelled = new HashSet<>(ids(jobs));
		due.forEach(reminder -> cancelled.remove(reminder.job().getId()));
		if (!cancelled.isEmpty()) {
			jobRepository.setStatus(cancelled, "CANCELLED");
		}
		return due;
	}

	/** Stores the final outcome. {@code error} names any browsers that failed, or is null. */
	@Transactional
	void finish(ReminderJob job, boolean sent, String error, Collection<UUID> goneDeviceIds) {
		deactivate(goneDeviceIds);
		complete(job, sent ? "SENT" : "FAILED", error);
	}

	/** Puts a job back so that the next run tries again. */
	@Transactional
	void release(ReminderJob job, Collection<UUID> goneDeviceIds) {
		deactivate(goneDeviceIds);
		jobRepository.setStatus(List.of(job.getId()), "PENDING");
	}

	/**
	 * Gives up on jobs that a crash left in progress. They may have been sent, and
	 * a missed reminder is better than a duplicate.
	 * @return how many there were
	 */
	@Transactional
	int failStuck() {
		List<ReminderJob> stuck = jobRepository.lockStuck();
		stuck.forEach(job -> complete(job, "FAILED", "Interrupted while sending"));
		return stuck.size();
	}

	private void complete(ReminderJob job, String status, String error) {
		jobRepository.setStatus(List.of(job.getId()), status);
		jobRepository.recordHistory(job.getId(), job.getOffset().notificationType(), error);
	}

	private void deactivate(Collection<UUID> deviceIds) {
		if (!deviceIds.isEmpty()) {
			deviceRepository.deactivate(deviceIds);
		}
	}

	private static boolean isDue(Instant dueTime, Instant now) {
		return !dueTime.isAfter(now) && dueTime.isAfter(now.minus(MAX_DELAY));
	}

	/** Everyone to remind of the event, each once however many of their follows match. */
	private Set<String> followers(UpcomingEvent event) {
		Set<String> followers = new HashSet<>(followerService.findEntityFollowers(event.participantIds()));
		if (COMPETITION_TYPES.contains(event.type())) {
			followers.addAll(followerService.findCompetitionFollowers(event.competitionId()));
		}
		return followers;
	}

	private static List<UUID> ids(List<ReminderJob> jobs) {
		return jobs.stream().map(ReminderJob::getId).toList();
	}

}
