package com.houko.houko.notification;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/notification-preferences")
class NotificationPreferencesController {

	private final NotificationPreferencesService service;

	NotificationPreferencesController(NotificationPreferencesService service) {
		this.service = service;
	}

	@GetMapping
	NotificationPreferencesDto get(@AuthenticationPrincipal Jwt jwt) {
		return service.get(jwt.getSubject());
	}

	@PutMapping
	NotificationPreferencesDto update(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody NotificationPreferencesDto preferences) {
		return service.update(jwt.getSubject(), preferences);
	}

}
