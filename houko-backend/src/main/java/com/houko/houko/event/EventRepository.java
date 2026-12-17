package com.houko.houko.event;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EventRepository extends JpaRepository<Event, UUID> {

	@Query("""
			SELECT e FROM Event e
			WHERE e.startTime > :after AND e.startTime <= :until AND e.status IN :statuses AND e.eventType IN :types
			""")
	List<Event> findStarting(@Param("after") Instant after, @Param("until") Instant until,
			@Param("statuses") Collection<String> statuses, @Param("types") Collection<String> types);

	List<Event> findByIdInAndStatusInAndStartTimeNotNull(Collection<UUID> ids, Collection<String> statuses);

	interface Participation {

		UUID getEventId();

		UUID getEntityId();

	}

	@Query(value = """
			SELECT event_id AS eventId, entity_id AS entityId FROM event_participants WHERE event_id IN (:eventIds)
			""", nativeQuery = true)
	List<Participation> findParticipations(@Param("eventIds") Collection<UUID> eventIds);

}
