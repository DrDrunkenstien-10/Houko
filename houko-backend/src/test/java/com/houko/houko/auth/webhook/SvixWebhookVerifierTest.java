package com.houko.houko.auth.webhook;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.houko.houko.support.SvixSigner;
import org.junit.jupiter.api.Test;

import static com.houko.houko.support.SvixSigner.TEST_SECRET;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SvixWebhookVerifierTest {

	private static final Instant NOW = Instant.parse("2026-12-11T12:00:00Z");

	private static final String MSG_ID = "msg_1";

	private static final String TIMESTAMP = String.valueOf(NOW.getEpochSecond());

	private static final String BODY = "{\"type\":\"user.created\",\"data\":{\"id\":\"user_1\"}}";

	private final SvixWebhookVerifier verifier = new SvixWebhookVerifier(TEST_SECRET,
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void acceptsValidSignature() {
		String sig = SvixSigner.sign(TEST_SECRET, MSG_ID, TIMESTAMP, BODY);
		assertThatCode(() -> verifier.verify(MSG_ID, TIMESTAMP, sig, BODY)).doesNotThrowAnyException();
	}

	@Test
	void acceptsWhenAnyOfSeveralSignaturesMatches() {
		String sig = "v1,bm90LXRoZS1yaWdodC1zaWc= " + SvixSigner.sign(TEST_SECRET, MSG_ID, TIMESTAMP, BODY);
		assertThatCode(() -> verifier.verify(MSG_ID, TIMESTAMP, sig, BODY)).doesNotThrowAnyException();
	}

	@Test
	void rejectsTamperedBody() {
		String sig = SvixSigner.sign(TEST_SECRET, MSG_ID, TIMESTAMP, BODY);
		assertThatThrownBy(() -> verifier.verify(MSG_ID, TIMESTAMP, sig, BODY.replace("user_1", "user_2")))
			.isInstanceOf(WebhookVerificationException.class);
	}

	@Test
	void rejectsSignatureFromAnotherSecret() {
		String otherSecret = "whsec_ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=";
		String sig = SvixSigner.sign(otherSecret, MSG_ID, TIMESTAMP, BODY);
		assertThatThrownBy(() -> verifier.verify(MSG_ID, TIMESTAMP, sig, BODY))
			.isInstanceOf(WebhookVerificationException.class);
	}

	@Test
	void rejectsTimestampOutsideTolerance() {
		String old = String.valueOf(NOW.minusSeconds(301).getEpochSecond());
		String sig = SvixSigner.sign(TEST_SECRET, MSG_ID, old, BODY);
		assertThatThrownBy(() -> verifier.verify(MSG_ID, old, sig, BODY))
			.isInstanceOf(WebhookVerificationException.class);
	}

	@Test
	void rejectsMissingHeaders() {
		String sig = SvixSigner.sign(TEST_SECRET, MSG_ID, TIMESTAMP, BODY);
		assertThatThrownBy(() -> verifier.verify(null, TIMESTAMP, sig, BODY))
			.isInstanceOf(WebhookVerificationException.class);
		assertThatThrownBy(() -> verifier.verify(MSG_ID, null, sig, BODY))
			.isInstanceOf(WebhookVerificationException.class);
		assertThatThrownBy(() -> verifier.verify(MSG_ID, TIMESTAMP, null, BODY))
			.isInstanceOf(WebhookVerificationException.class);
	}

}
