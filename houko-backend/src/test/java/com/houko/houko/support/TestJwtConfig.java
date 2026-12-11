package com.houko.houko.support;

import java.time.Instant;
import java.util.Date;

import com.houko.houko.auth.ClerkJwtValidators;
import com.houko.houko.auth.ClerkProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Replaces Clerk's JWKS with a local RSA key, keeping the real Clerk
 * validators, so tests exercise actual signature and claim checks.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestJwtConfig {

	public static final String ISSUER = "https://clerk.houko.test";

	public static final String AUTHORIZED_PARTY = "http://localhost:3000";

	private static final RSAKey KEY = generate();

	@Bean
	@Primary
	JwtDecoder testJwtDecoder(ClerkProperties properties) throws JOSEException {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build();
		decoder.setJwtValidator(ClerkJwtValidators.create(properties));
		return decoder;
	}

	public static String token(String subject) {
		return token(subject, ISSUER, AUTHORIZED_PARTY, Instant.now().plusSeconds(60));
	}

	public static String token(String subject, String issuer, String azp, Instant expiresAt) {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(subject)
			.issuer(issuer)
			.claim("azp", azp)
			.issueTime(Date.from(expiresAt.minusSeconds(120)))
			.notBeforeTime(Date.from(expiresAt.minusSeconds(120)))
			.expirationTime(Date.from(expiresAt))
			.build();
		return sign(claims, KEY);
	}

	/** Signs with a fresh key the decoder doesn't trust. */
	public static String tokenWithUnknownKey(String subject) {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(subject)
			.issuer(ISSUER)
			.expirationTime(Date.from(Instant.now().plusSeconds(60)))
			.build();
		return sign(claims, generate());
	}

	private static String sign(JWTClaimsSet claims, RSAKey key) {
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
					claims);
			jwt.sign(new RSASSASigner(key));
			return jwt.serialize();
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static RSAKey generate() {
		try {
			return new RSAKeyGenerator(2048).keyID("test").generate();
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
