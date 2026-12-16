package com.houko.houko.catalogue;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/competitions")
class CompetitionController {

	private final CatalogueService catalogueService;

	CompetitionController(CatalogueService catalogueService) {
		this.catalogueService = catalogueService;
	}

	/** Active competitions in the given sports, or in every active sport when none are given. */
	@GetMapping
	List<CompetitionResponse> list(@RequestParam(name = "sport", required = false) List<String> sports) {
		return catalogueService.listActiveCompetitions(sports == null ? List.of() : sports);
	}

	/** The teams or participants of each requested competition's current season, grouped by competition. */
	@GetMapping("/entities")
	List<CompetitionEntitiesResponse> entities(@RequestParam(name = "competition") List<UUID> competitionIds) {
		return catalogueService.listCurrentEntities(competitionIds);
	}

}
