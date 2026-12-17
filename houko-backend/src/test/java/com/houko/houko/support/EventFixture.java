package com.houko.houko.support;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

/** Inserts events with SQL, as no data provider writes them yet. */
public final class EventFixture {

	private EventFixture() {
	}

	public static UUID insertEvent(JdbcTemplate jdbc, String competitionSlug, String type, String name,
			Instant startTime, String... participantNames) {
		UUID eventId = jdbc.queryForObject("""
				INSERT INTO events (sport_id, competition_id, name, event_type, start_time, status)
				SELECT sport_id, id, ?, ?, ?, 'SCHEDULED' FROM competitions WHERE slug = ? RETURNING id
				""", UUID.class, name, type, startTime == null ? null : Timestamp.from(startTime), competitionSlug);
		for (String participant : participantNames) {
			jdbc.update("""
					INSERT INTO event_participants (event_id, entity_id, sport_id)
					SELECT ?, id, sport_id FROM entities WHERE name = ?
					""", eventId, participant);
		}
		return eventId;
	}

	/** Removes every event and whatever refers to it. */
	public static void deleteEvents(JdbcTemplate jdbc) {
		jdbc.update("DELETE FROM notification_history");
		jdbc.update("DELETE FROM notification_jobs");
		jdbc.update("DELETE FROM event_participants");
		jdbc.update("DELETE FROM events");
	}

}
