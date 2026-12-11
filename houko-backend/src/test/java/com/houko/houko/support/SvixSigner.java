package com.houko.houko.support;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Produces Svix "v1,<sig>" signatures the way Clerk does, for tests. */
public final class SvixSigner {

	/** Matches houko.clerk.webhook-secret in application-test.properties. */
	public static final String TEST_SECRET = "whsec_MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

	private SvixSigner() {
	}

	public static String sign(String secret, String msgId, String timestamp, String body) {
		try {
			byte[] key = Base64.getDecoder().decode(secret.substring("whsec_".length()));
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(key, "HmacSHA256"));
			byte[] sig = mac.doFinal((msgId + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
			return "v1," + Base64.getEncoder().encodeToString(sig);
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

}
