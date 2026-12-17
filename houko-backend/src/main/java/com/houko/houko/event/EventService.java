package com.houko.houko.event;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public API of the event module. */
@Service
public class EventService {

	/** Statuses of an event that is still expected to start at its start time. */
	private static final Set<String> UPCOMING = Set.of("SCHEDULED", "DELAYED");

	private final EventRepository eventRepository;

	EventService(EventRepository eventRepository) {
		this.eventRepository = eventRepository;
	}

	/** Upcoming events of the given types that start after {@code after} and no later than {@code until}. */
	@Transactional(readOnly = true)
	public List<UpcomingEvent> findUpcomingStarting(Instant after, Instant until, Collection<String> types) {
		return withParticipants(eventRepository.findStarting(after, until, UPCOMING, types));
	}

	/** Those of the given events that are still upcoming and have a start time. */
	@Transactional(readOnly = true)
	public List<UpcomingEvent> findUpcoming(Collection<UUID> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		return withParticipants(eventRepository.findByIdInAndStatusInAndStartTimeNotNull(ids, UPCOMING));
	}

	private List<UpcomingEvent> withParticipants(List<Event> events) {
		if (events.isEmpty()) {
			return List.of();
		}
		Map<UUID, Set<UUID>> participants = eventRepository
			.findParticipations(events.stream().map(Event::getId).toList())
			.stream()
			.collect(Collectors.groupingBy(EventRepository.Participation::getEventId,
					Collectors.mapping(EventRepository.Participation::getEntityId, Collectors.toSet())));
		return events.stream()
			.map(e -> new UpcomingEvent(e.getId(), e.getCompetitionId(), e.getName(), e.getEventType(),
					e.getStartTime(), participants.getOrDefault(e.getId(), Set.of())))
			.toList();
	}

}
