package com.houko.houko.event;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A match, race, round, game or other sporting event. Read-only: rows will come
 * from a data provider. Only the columns something reads are mapped.
 */
@Entity
@Table(name = "events")
class Event {

	@Id
	private UUID id;

	@Column(name = "competition_id", nullable = false)
	private UUID competitionId;

	@Column(nullable = false, length = 300)
	private String name;

	@Column(name = "event_type", nullable = false, length = 50)
	private String eventType;

	@Column(name = "start_time")
	private Instant startTime;

	@Column(nullable = false, length = 30)
	private String status;

	protected Event() {
	}

	UUID getId() {
		return id;
	}

	UUID getCompetitionId() {
		return competitionId;
	}

	String getName() {
		return name;
	}

	String getEventType() {
		return eventType;
	}

	Instant getStartTime() {
		return startTime;
	}

}
