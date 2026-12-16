package com.houko.houko.catalogue;

import java.util.List;
import java.util.UUID;

/** The teams or participants of one competition's current season. */
public record CompetitionEntitiesResponse(UUID competitionId, List<EntityResponse> entities) {
}
