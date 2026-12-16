package com.houko.houko.preference;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

record SelectCompetitionsRequest(@NotEmpty List<@NotNull UUID> competitionIds) {
}
