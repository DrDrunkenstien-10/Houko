package com.houko.houko.event;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * An event that is still due to start, with the teams and individuals taking part.
 *
 * @param type e.g. {@code MATCH}, {@code RACE} or {@code ROUND}
 */
public record UpcomingEvent(UUID id, UUID competitionId, String name, String type, Instant startTime,
		Set<UUID> participantIds) {
}
