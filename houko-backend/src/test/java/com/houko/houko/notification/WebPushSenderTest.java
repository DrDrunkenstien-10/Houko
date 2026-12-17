package com.houko.houko.notification;

import java.net.InetSocketAddress;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import com.houko.houko.notification.PushSender.Outcome;
import com.houko.houko.notification.PushSender.Target;
import com.houko.houko.support.PushKeys;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sends to a local HTTP server standing in for a push service. */
class WebPushSenderTest {

	private HttpServer server;

	private ECPublicKey vapidPublicKey;

	private WebPushSender sender;

	private int status = 201;

	private Headers headers;

	private byte[] body;

	@BeforeEach
	void setUp() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			headers = exchange.getRequestHeaders();
			body = exchange.getRequestBody().readAllBytes();
			exchange.getResponseHeaders().add("Location", "/elsewhere");
			exchange.sendResponseHeaders(status, -1);
			exchange.close();
		});
		server.start();

		KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
		generator.initialize(new ECGenParameterSpec("secp256r1"));
		var keys = generator.generateKeyPair();
		vapidPublicKey = (ECPublicKey) keys.getPublic();
		byte[] x509 = vapidPublicKey.getEncoded();
		sender = new WebPushSender(new PushProperties(base64(Arrays.copyOfRange(x509, x509.length - 65, x509.length)),
				base64(((ECPrivateKey) keys.getPrivate()).getS().toByteArray()), "mailto:test@houko.test"));
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	@Test
	void sendsAnEncryptedSignedMessage() throws Exception {
		assertThat(send().outcome()).isEqualTo(Outcome.DELIVERED);

		assertThat(headers.getFirst("TTL")).isEqualTo("3600");
		assertThat(headers.getFirst("Topic")).isEqualTo("topic1");
		assertThat(headers.getFirst("Urgency")).isEqualTo("high");
		assertThat(headers.getFirst("Content-Encoding")).isEqualTo("aes128gcm");
		assertThat(new String(body)).doesNotContain("secret message");

		String jwt = headers.getFirst("Authorization").replaceFirst("^vapid t=([^,]+),.*$", "$1");
		SignedJWT parsed = SignedJWT.parse(jwt);
		assertThat(parsed.verify(new ECDSAVerifier(vapidPublicKey))).isTrue();
		assertThat(parsed.getJWTClaimsSet().getAudience()).containsExactly(origin());
		assertThat(parsed.getJWTClaimsSet().getSubject()).isEqualTo("mailto:test@houko.test");
		assertThat(parsed.getJWTClaimsSet().getExpirationTime()).isAfter(Instant.now());
	}

	@ParameterizedTest
	@CsvSource({ "200,DELIVERED", "201,DELIVERED", "302,REJECTED", "400,REJECTED", "403,REJECTED", "404,GONE",
			"410,GONE", "413,REJECTED", "429,TRANSIENT", "500,TRANSIENT", "503,TRANSIENT" })
	void mapsTheResponseStatus(int responseStatus, Outcome expected) {
		status = responseStatus;
		PushSender.Result result = send();
		assertThat(result.outcome()).isEqualTo(expected);
		assertThat(result.detail()).isEqualTo("HTTP " + responseStatus);
	}

	@Test
	void unreachableServiceIsTransient() {
		server.stop(0);
		assertThat(send().outcome()).isEqualTo(Outcome.TRANSIENT);
	}

	@Test
	void unusableKeysAreRejected() {
		PushSender.Result result = sender.send(new Target(origin() + "/push", "AAAA", PushKeys.AUTH), "x", "topic1",
				Duration.ofHours(1));
		assertThat(result.outcome()).isEqualTo(Outcome.REJECTED);
	}

	@Test
	void refusesToStartWithMissingOrInvalidKeys() {
		assertThatThrownBy(() -> new PushProperties("", "x", "mailto:a@b.c")).hasMessageContaining("VAPID_PUBLIC_KEY");
		assertThatThrownBy(() -> new WebPushSender(new PushProperties("AAAA", "AAAA", "mailto:a@b.c")))
			.isInstanceOf(IllegalStateException.class);
	}

	private PushSender.Result send() {
		return sender.send(new Target(origin() + "/push", PushKeys.P256DH, PushKeys.AUTH), "secret message", "topic1",
				Duration.ofHours(1));
	}

	private String origin() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	private static String base64(byte[] bytes) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
