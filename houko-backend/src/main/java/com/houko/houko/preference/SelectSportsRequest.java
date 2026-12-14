package com.houko.houko.preference;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

record SelectSportsRequest(@NotEmpty List<@NotBlank String> sports) {
}
