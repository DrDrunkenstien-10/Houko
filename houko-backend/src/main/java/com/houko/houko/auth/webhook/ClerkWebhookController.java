package com.houko.houko.auth.webhook;

import com.houko.houko.profile.ProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Keeps profiles in sync with Clerk. Every handler is idempotent, because Svix
 * retries deliveries.
 */
@RestController
@RequestMapping("/api/v1/webhooks/clerk")
class ClerkWebhookController {

	private static final Logger log = LoggerFactory.getLogger(ClerkWebhookController.class);

	private final SvixWebhookVerifier verifier;

	private final JsonMapper jsonMapper;

	private final ProfileService profileService;

	ClerkWebhookController(SvixWebhookVerifier verifier, JsonMapper jsonMapper, ProfileService profileService) {
		this.verifier = verifier;
		this.jsonMapper = jsonMapper;
		this.profileService = profileService;
	}

	@PostMapping
	ResponseEntity<Void> receive(@RequestHeader(name = "svix-id", required = false) String msgId,
			@RequestHeader(name = "svix-timestamp", required = false) String timestamp,
			@RequestHeader(name = "svix-signature", required = false) String signature,
			@RequestBody String body) {
		ClerkWebhookEvent event;
		try {
			// Verify against the raw body: the signature covers those exact bytes.
			verifier.verify(msgId, timestamp, signature, body);
			event = parse(body);
		}
		catch (WebhookVerificationException ex) {
			log.warn("Rejected Clerk webhook {}: {}", msgId, ex.getBody().getDetail());
			throw ex;
		}
		String userId = event.data().id();

		switch (event.type()) {
			case "user.created", "user.updated" ->
				profileService.upsertFromClerk(userId, event.data().displayName(), event.data().updatedAt());
			case "user.deleted" -> profileService.deleteFromClerk(userId);
			default -> log.debug("Ignoring Clerk webhook {} of type {}", msgId, event.type());
		}
		return ResponseEntity.noContent().build();
	}

	private ClerkWebhookEvent parse(String body) {
		ClerkWebhookEvent event;
		try {
			event = jsonMapper.readValue(body, ClerkWebhookEvent.class);
		}
		catch (JacksonException ex) {
			throw new WebhookVerificationException("Malformed webhook payload");
		}
		if (event.type() == null || event.data() == null || event.data().id() == null) {
			throw new WebhookVerificationException("Webhook payload is missing type or data.id");
		}
		return event;
	}

}
