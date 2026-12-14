package com.houko.houko.catalogue;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sports")
class SportController {

	private final CatalogueService catalogueService;

	SportController(CatalogueService catalogueService) {
		this.catalogueService = catalogueService;
	}

	@GetMapping
	List<SportResponse> list() {
		return catalogueService.listActiveSports();
	}

}
