package com.houko.houko.notification;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

import com.zerodeplibs.webpush.key.PublicKeySources;

/**
 * Checks a subscription sent by a client. The server later makes requests to
 * the endpoint, so only the browsers' own push services are allowed; anything
 * else could aim those requests at internal systems (SSRF).
 */
final class PushSubscriptionValidator {

	/** Chrome and other Chromium browsers. */
	private static final String GOOGLE = "fcm.googleapis.com";

	/** Firefox, Safari and Edge, which use subdomains. */
	private static final List<String> ALLOWED_SUFFIXES = List.of(".push.services.mozilla.com", ".push.apple.com",
			".notify.windows.com");

	private static final int AUTH_SECRET_BYTES = 16;

	private PushSubscriptionValidator() {
	}

	static void validate(PushSubscriptionRequest request) {
		if (!isPushService(request.endpoint())) {
			throw new InvalidPushSubscriptionException("The endpoint is not a supported push service");
		}
		if (!hasValidKeys(request.keys())) {
			throw new InvalidPushSubscriptionException("The subscription keys are invalid");
		}
	}

	private static boolean isPushService(String endpoint) {
		URI uri;
		try {
			uri = new URI(endpoint);
		}
		catch (URISyntaxException ex) {
			return false;
		}
		if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null
				|| (uri.getPort() != -1 && uri.getPort() != 443)) {
			return false;
		}
		String host = uri.getHost().toLowerCase(Locale.ROOT);
		return host.equals(GOOGLE) || ALLOWED_SUFFIXES.stream().anyMatch(host::endsWith);
	}

	private static boolean hasValidKeys(PushSubscriptionRequest.Keys keys) {
		try {
			Base64.Decoder decoder = Base64.getUrlDecoder();
			// Also checks that the point is on the curve.
			PublicKeySources.ofUncompressedBytes(decoder.decode(keys.p256dh())).extract();
			return decoder.decode(keys.auth()).length == AUTH_SECRET_BYTES;
		}
		catch (RuntimeException ex) {
			return false;
		}
	}

}
