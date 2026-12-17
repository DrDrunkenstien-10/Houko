package com.houko.houko.notification;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class PushController {

	private final PushDeviceService pushDeviceService;

	private final PushProperties properties;

	PushController(PushDeviceService pushDeviceService, PushProperties properties) {
		this.pushDeviceService = pushDeviceService;
		this.properties = properties;
	}

	/** The key a browser needs to subscribe. Served here so it's configured in one place. */
	@GetMapping("/push/public-key")
	PublicKeyResponse publicKey() {
		return new PublicKeyResponse(properties.vapidPublicKey());
	}

	@PutMapping("/me/push-subscriptions")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void register(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PushSubscriptionRequest request) {
		pushDeviceService.register(jwt.getSubject(), request);
	}

	record PublicKeyResponse(String publicKey) {
	}

}
