package com.houko.houko.preference;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** The whole follow list; it may be empty, because following teams and players is optional. */
record FollowEntitiesRequest(@NotNull List<@NotNull UUID> entityIds) {
}
