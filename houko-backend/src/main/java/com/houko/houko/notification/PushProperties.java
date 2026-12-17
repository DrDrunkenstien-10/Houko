package com.houko.houko.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Web Push settings, bound from {@code houko.push.*}. The VAPID key pair
 * identifies this server to the browsers' push services. The app refuses to
 * start without it.
 *
 * @param vapidPublicKey base64url, as {@code npx web-push generate-vapid-keys} prints it
 * @param vapidPrivateKey base64url, from the same command
 * @param vapidSubject a {@code mailto:} or {@code https:} contact for the push services
 */
@ConfigurationProperties("houko.push")
record PushProperties(String vapidPublicKey, String vapidPrivateKey, String vapidSubject) {

	PushProperties {
		require(vapidPublicKey, "houko.push.vapid-public-key (VAPID_PUBLIC_KEY)");
		require(vapidPrivateKey, "houko.push.vapid-private-key (VAPID_PRIVATE_KEY)");
		require(vapidSubject, "houko.push.vapid-subject (VAPID_SUBJECT)");
	}

	private static void require(String value, String name) {
		if (value == null || value.isBlank()) {
			throw new IllegalStateException(name + " must be set");
		}
	}

}
