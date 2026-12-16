package com.houko.houko.catalogue;

import java.util.UUID;

/** A team or individual participant. {@code type} is {@code TEAM} or {@code PERSON}. */
public record EntityResponse(UUID id, String sportSlug, String name, String type, String country) {
}
