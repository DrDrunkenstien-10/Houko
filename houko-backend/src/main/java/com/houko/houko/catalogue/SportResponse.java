package com.houko.houko.catalogue;

import java.util.UUID;

public record SportResponse(UUID id, String slug, String name) {

	static SportResponse from(Sport sport) {
		return new SportResponse(sport.getId(), sport.getSlug(), sport.getName());
	}

}
