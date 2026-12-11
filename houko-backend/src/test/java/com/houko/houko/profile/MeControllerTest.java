package com.houko.houko.profile;

import java.time.Instant;

import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class MeControllerTest {

	private static final String USER = "user_me";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void clean() {
		jdbc.update("DELETE FROM profiles");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsMalformedToken() throws Exception {
		mvc.perform(get("/api/v1/me").header("Authorization", "Bearer not-a-jwt"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsTokenSignedByUnknownKey() throws Exception {
		mvc.perform(get("/api/v1/me").header("Authorization", bearer(TestJwtConfig.tokenWithUnknownKey(USER))))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsExpiredToken() throws Exception {
		String token = TestJwtConfig.token(USER, TestJwtConfig.ISSUER, TestJwtConfig.AUTHORIZED_PARTY,
				Instant.now().minusSeconds(600));
		mvc.perform(get("/api/v1/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsWrongIssuer() throws Exception {
		String token = TestJwtConfig.token(USER, "https://evil.example", TestJwtConfig.AUTHORIZED_PARTY,
				Instant.now().plusSeconds(60));
		mvc.perform(get("/api/v1/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsUnauthorizedParty() throws Exception {
		String token = TestJwtConfig.token(USER, TestJwtConfig.ISSUER, "https://evil.example",
				Instant.now().plusSeconds(60));
		mvc.perform(get("/api/v1/me").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		mvc.perform(get("/api/v1/me").header("Authorization", bearer(TestJwtConfig.token(USER))))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void returnsOnlyTheCallersProfile() throws Exception {
		jdbc.update("INSERT INTO profiles (id, display_name) VALUES (?, ?)", USER, "Ada Lovelace");
		jdbc.update("INSERT INTO profiles (id, display_name) VALUES (?, ?)", "user_other", "Someone Else");

		mvc.perform(get("/api/v1/me").header("Authorization", bearer(TestJwtConfig.token(USER))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(USER))
			.andExpect(jsonPath("$.displayName").value("Ada Lovelace"))
			.andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
			.andExpect(jsonPath("$.createdAt").exists());
	}

	private static String bearer(String token) {
		return "Bearer " + token;
	}

}
