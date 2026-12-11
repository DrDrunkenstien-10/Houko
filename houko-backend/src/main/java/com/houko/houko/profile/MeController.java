package com.houko.houko.profile;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
class MeController {

	private final ProfileService profileService;

	MeController(ProfileService profileService) {
		this.profileService = profileService;
	}

	@GetMapping
	ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
		return profileService.getProfile(jwt.getSubject());
	}

}
