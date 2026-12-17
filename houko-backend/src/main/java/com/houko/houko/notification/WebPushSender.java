package com.houko.houko.notification;

import java.io.IOException;
import java.math.BigInteger;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECPrivateKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

import com.zerodeplibs.webpush.PushSubscription;
import com.zerodeplibs.webpush.VAPIDKeyPair;
import com.zerodeplibs.webpush.VAPIDKeyPairs;
import com.zerodeplibs.webpush.httpclient.StandardHttpClientRequestPreparer;
import com.zerodeplibs.webpush.key.PrivateKeySources;
import com.zerodeplibs.webpush.key.PublicKeySource;
import com.zerodeplibs.webpush.key.PublicKeySources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

/** Web Push (RFC 8030) with encrypted payloads (RFC 8291) and VAPID (RFC 8292). */
@Component
class WebPushSender implements PushSender {

	private static final Logger log = LoggerFactory.getLogger(WebPushSender.class);

	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	// Endpoints come from clients, so never follow a redirect to somewhere unchecked.
	private final HttpClient httpClient = HttpClient.newBuilder()
		.connectTimeout(TIMEOUT)
		.followRedirects(HttpClient.Redirect.NEVER)
		.build();

	private final VAPIDKeyPair vapidKeys;

	private final String vapidSubject;

	WebPushSender(PushProperties properties) {
		this.vapidKeys = vapidKeys(properties);
		this.vapidSubject = properties.vapidSubject();
	}

	@Override
	public Result send(Target target, String payload, String topic, Duration ttl) {
		try {
			HttpRequest request = StandardHttpClientRequestPreparer.getBuilder()
				.pushSubscription(subscription(target))
				.vapidJWTSubject(vapidSubject)
				.vapidJWTExpiresAfter(15, TimeUnit.MINUTES)
				.pushMessage(payload)
				.topic(topic)
				.ttl(ttl.toSeconds(), TimeUnit.SECONDS)
				.urgencyHigh()
				.build(vapidKeys)
				.toRequestBuilder()
				.timeout(TIMEOUT)
				.build();
			int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
			return new Result(outcome(status), "HTTP " + status);
		}
		catch (IOException ex) {
			return new Result(Outcome.TRANSIENT, ex.getClass().getSimpleName());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return new Result(Outcome.TRANSIENT, "Interrupted");
		}
		catch (RuntimeException ex) {
			// Only the type: the message could contain the endpoint, which is a secret.
			log.warn("Could not build a push message: {}", ex.getClass().getName());
			return new Result(Outcome.REJECTED, ex.getClass().getSimpleName());
		}
	}

	static Outcome outcome(int status) {
		if (status >= 200 && status < 300) {
			return Outcome.DELIVERED;
		}
		if (status == 404 || status == 410) {
			return Outcome.GONE;
		}
		return (status == 429 || status >= 500) ? Outcome.TRANSIENT : Outcome.REJECTED;
	}

	private static PushSubscription subscription(Target target) {
		PushSubscription.Keys keys = new PushSubscription.Keys();
		keys.setP256dh(target.p256dh());
		keys.setAuth(target.auth());
		PushSubscription subscription = new PushSubscription();
		subscription.setEndpoint(target.endpoint());
		subscription.setKeys(keys);
		return subscription;
	}

	/** Builds the key pair from the raw base64url form; the private key shares the public key's curve. */
	private static VAPIDKeyPair vapidKeys(PushProperties properties) {
		try {
			Base64.Decoder decoder = Base64.getUrlDecoder();
			PublicKeySource publicKey = PublicKeySources
				.ofUncompressedBytes(decoder.decode(properties.vapidPublicKey()));
			ECPublicKey curve = publicKey.extract();
			ECPrivateKey privateKey = (ECPrivateKey) KeyFactory.getInstance("EC")
				.generatePrivate(new ECPrivateKeySpec(
						new BigInteger(1, decoder.decode(properties.vapidPrivateKey())), curve.getParams()));
			return VAPIDKeyPairs.of(PrivateKeySources.ofECPrivateKey(privateKey), publicKey);
		}
		catch (GeneralSecurityException | RuntimeException ex) {
			throw new IllegalStateException("houko.push.vapid-public-key or vapid-private-key is not a valid VAPID key",
					ex);
		}
	}

}
