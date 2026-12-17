package com.houko.houko.event;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.houko.houko.support.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.houko.houko.support.EventFixture.deleteEvents;
import static com.houko.houko.support.EventFixture.insertEvent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class EventServiceTest {

	private static final Instant START = Instant.parse("2027-03-01T15:00:00Z");

	@Autowired
	EventService eventService;

	@Autowired
	JdbcTemplate jdbc;

	@AfterEach
	void cleanUp() {
		deleteEvents(jdbc);
	}

	@Test
	void findsUpcomingEventWithItsParticipants() {
		UUID id = insertEvent(jdbc, "la-liga", "MATCH", "Barcelona vs Real Madrid", START, "Barcelona", "Real Madrid");

		List<UpcomingEvent> events = eventService.findUpcomingStarting(START.minusSeconds(60), START, Set.of("MATCH"));

		UUID competition = jdbc.queryForObject("SELECT id FROM competitions WHERE slug = 'la-liga'", UUID.class);
		Set<UUID> participants = Set.of(entity("Barcelona"), entity("Real Madrid"));
		assertThat(events).containsExactly(
				new UpcomingEvent(id, competition, "Barcelona vs Real Madrid", "MATCH", START, participants));
		assertThat(eventService.findUpcoming(List.of(id))).isEqualTo(events);
	}

	@Test
	void startTimeRangeExcludesItsStartAndIncludesItsEnd() {
		insertEvent(jdbc, "la-liga", "MATCH", "Match", START);

		assertThat(eventService.findUpcomingStarting(START, START.plusSeconds(60), Set.of("MATCH"))).isEmpty();
		assertThat(eventService.findUpcomingStarting(START.minusSeconds(60), START, Set.of("MATCH"))).hasSize(1);
	}

	@Test
	void skipsOtherTypesAndEventsNoLongerDueToStart() {
		UUID id = insertEvent(jdbc, "la-liga", "MATCH", "Match", START);
		assertThat(eventService.findUpcomingStarting(START.minusSeconds(60), START, Set.of("RACE"))).isEmpty();

		for (String status : List.of("LIVE", "COMPLETED", "POSTPONED", "CANCELLED", "ABANDONED", "UNKNOWN")) {
			jdbc.update("UPDATE events SET status = ? WHERE id = ?", status, id);
			assertThat(eventService.findUpcomingStarting(START.minusSeconds(60), START, Set.of("MATCH"))).as(status)
				.isEmpty();
			assertThat(eventService.findUpcoming(List.of(id))).as(status).isEmpty();
		}

		jdbc.update("UPDATE events SET status = 'DELAYED' WHERE id = ?", id);
		assertThat(eventService.findUpcoming(List.of(id))).hasSize(1);
	}

	@Test
	void skipsEventWithoutStartTime() {
		UUID id = insertEvent(jdbc, "la-liga", "MATCH", "Match", null);
		assertThat(eventService.findUpcoming(List.of(id))).isEmpty();
	}

	@Test
	void databaseRejectsCrossSportEventAndParticipant() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO events (sport_id, competition_id, name, event_type, status)
				SELECT s.id, c.id, 'x', 'MATCH', 'SCHEDULED' FROM sports s, competitions c
				WHERE s.slug = 'football' AND c.slug = 'ipl'
				""")).isInstanceOf(DataAccessException.class);
		assertThatThrownBy(() -> insertEvent(jdbc, "la-liga", "MATCH", "Match", START, "India"))
			.isInstanceOf(DataAccessException.class);
	}

	@Test
	void databaseRejectsSeasonOrParentOfAnotherCompetition() {
		UUID id = insertEvent(jdbc, "la-liga", "MATCH", "Match", START);
		UUID other = insertEvent(jdbc, "premier-league", "MATCH", "Other", START);

		assertThatThrownBy(() -> jdbc.update("""
				UPDATE events SET season_id = (SELECT id FROM seasons WHERE name = 'Premier League 2026/27') WHERE id = ?
				""", id)).isInstanceOf(DataAccessException.class);
		assertThatThrownBy(() -> jdbc.update("UPDATE events SET parent_event_id = ? WHERE id = ?", other, id))
			.isInstanceOf(DataAccessException.class);
	}

	@Test
	void databaseRejectsUnknownStatusAndDuplicateParticipant() {
		UUID id = insertEvent(jdbc, "la-liga", "MATCH", "Match", START, "Barcelona");

		assertThatThrownBy(() -> jdbc.update("UPDATE events SET status = 'SOON' WHERE id = ?", id))
			.isInstanceOf(DataAccessException.class);
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO event_participants (event_id, entity_id, sport_id)
				SELECT event_id, entity_id, sport_id FROM event_participants WHERE event_id = ?
				""", id)).isInstanceOf(DataAccessException.class);
	}

	private UUID entity(String name) {
		return jdbc.queryForObject("SELECT id FROM entities WHERE name = ?", UUID.class, name);
	}

}
