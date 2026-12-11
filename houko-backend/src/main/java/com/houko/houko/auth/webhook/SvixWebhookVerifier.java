package com.houko.houko.auth.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.houko.houko.auth.ClerkProperties;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Verifies Clerk webhooks, which are signed with Svix's scheme: base64
 * HMAC-SHA256 of {@code svix-id.svix-timestamp.body}, keyed by the decoded
 * {@code whsec_} secret.
 */
@Component
class SvixWebhookVerifier {

	private static final String SECRET_PREFIX = "whsec_";

	private static final Duration TOLERANCE = Duration.ofMinutes(5);

	private final byte[] key;

	private final Clock clock;

	@Autowired
	SvixWebhookVerifier(ClerkProperties properties) {
		this(properties.webhookSecret(), Clock.systemUTC());
	}

	SvixWebhookVerifier(String secret, Clock clock) {
		String encoded = secret.startsWith(SECRET_PREFIX) ? secret.substring(SECRET_PREFIX.length()) : secret;
		this.key = Base64.getDecoder().decode(encoded);
		this.clock = clock;
	}

	void verify(String msgId, String timestamp, String signatureHeader, String body) {
		if (msgId == null || timestamp == null || signatureHeader == null) {
			throw new WebhookVerificationException("Missing Svix headers");
		}
		Instant sentAt;
		try {
			sentAt = Instant.ofEpochSecond(Long.parseLong(timestamp));
		}
		catch (NumberFormatException ex) {
			throw new WebhookVerificationException("Invalid Svix timestamp");
		}
		Instant now = clock.instant();
		if (sentAt.isBefore(now.minus(TOLERANCE)) || sentAt.isAfter(now.plus(TOLERANCE))) {
			throw new WebhookVerificationException("Svix timestamp outside tolerance");
		}

		byte[] expected = sign(msgId + "." + timestamp + "." + body);
		// The header holds space-separated "v1,<base64>" entries, one per active secret.
		for (String entry : signatureHeader.split(" ")) {
			int comma = entry.indexOf(',');
			if (comma < 0 || !"v1".equals(entry.substring(0, comma))) {
				continue;
			}
			byte[] candidate;
			try {
				candidate = Base64.getDecoder().decode(entry.substring(comma + 1));
			}
			catch (IllegalArgumentException ex) {
				continue;
			}
			if (MessageDigest.isEqual(expected, candidate)) {
				return;
			}
		}
		throw new WebhookVerificationException("No matching Svix signature");
	}

	private byte[] sign(String content) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(key, "HmacSHA256"));
			return mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("HmacSHA256 unavailable", ex);
		}
	}

}
