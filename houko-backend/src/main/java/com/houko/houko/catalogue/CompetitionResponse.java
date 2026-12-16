package com.houko.houko.catalogue;

import java.util.UUID;

/** A competition. Its slug is unique only within its sport, so clients address it by id. */
public record CompetitionResponse(UUID id, String sportSlug, String slug, String name) {
}
