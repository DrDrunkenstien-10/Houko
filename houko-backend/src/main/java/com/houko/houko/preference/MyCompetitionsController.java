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
@RequestMapping("/api/v1/me/competitions")
class MyCompetitionsController {

	private final UserCompetitionService userCompetitionService;

	MyCompetitionsController(UserCompetitionService userCompetitionService) {
		this.userCompetitionService = userCompetitionService;
	}

	@GetMapping
	MyCompetitionsResponse get(@AuthenticationPrincipal Jwt jwt) {
		return new MyCompetitionsResponse(userCompetitionService.getSelectedCompetitions(jwt.getSubject()));
	}

	@PutMapping
	MyCompetitionsResponse replace(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody SelectCompetitionsRequest request) {
		return new MyCompetitionsResponse(
				userCompetitionService.replaceSelectedCompetitions(jwt.getSubject(), request.competitionIds()));
	}

}
