package com.houko.houko.notification;

import java.time.Duration;

/** Sends one push message to one browser. Never throws: every failure is a {@link Result}. */
interface PushSender {

	/**
	 * @param payload the message, encrypted before it leaves the server
	 * @param topic replaces an undelivered message with the same topic; at most 32 base64url characters
	 * @param ttl how long the push service keeps trying if the device is offline
	 */
	Result send(Target target, String payload, String topic, Duration ttl);

	/** A browser's push address and encryption keys (base64url). */
	record Target(String endpoint, String p256dh, String auth) {
	}

	/** @param detail a short reason for a failure, safe to store and log */
	record Result(Outcome outcome, String detail) {
	}

	enum Outcome {

		/** The push service accepted the message. */
		DELIVERED,
		/** The subscription no longer exists and never will again. */
		GONE,
		/** Worth trying again later. */
		TRANSIENT,
		/** Trying again would fail the same way. */
		REJECTED

	}

}
