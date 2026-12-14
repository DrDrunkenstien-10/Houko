package com.houko.houko.preference;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/sports")
class MySportsController {

	private final UserSportService userSportService;

	MySportsController(UserSportService userSportService) {
		this.userSportService = userSportService;
	}

	@GetMapping
	MySportsResponse get(@AuthenticationPrincipal Jwt jwt) {
		return new MySportsResponse(userSportService.getSelectedSports(jwt.getSubject()));
	}

	@PutMapping
	MySportsResponse replace(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SelectSportsRequest request) {
		return new MySportsResponse(userSportService.replaceSelectedSports(jwt.getSubject(), request.sports()));
	}

}
