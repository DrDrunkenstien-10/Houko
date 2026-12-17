package com.houko.houko.notification;

import com.houko.houko.profile.ProfileService;
import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.PushKeys;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class PushControllerTest {

	private static final String PATH = "/api/v1/me/push-subscriptions";

	private static final String USER = "user_push";

	private static final String OTHER = "user_other";

	private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ProfileService profileService;

	@Autowired
	PushProperties properties;

	@BeforeEach
	void setUp() {
		jdbc.update("DELETE FROM profiles");
		jdbc.update("DELETE FROM deleted_users");
		profileService.upsertFromClerk(USER, "Ada", null);
		profileService.upsertFromClerk(OTHER, "Bob", null);
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/push/public-key")).andExpect(status().isUnauthorized());
		mvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content(body(ENDPOINT)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void servesThePublicKey() throws Exception {
		mvc.perform(get("/api/v1/push/public-key").header("Authorization", "Bearer " + TestJwtConfig.token(USER)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.publicKey").value(properties.vapidPublicKey()));
	}

	@Test
	void registersSeveralBrowsersAndRepeatIsHarmless() throws Exception {
		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());
		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());
		register(USER, body("https://updates.push.services.mozilla.com/wpush/v2/x")).andExpect(status().isNoContent());

		assertThat(count(USER)).isEqualTo(2);
	}

	@Test
	void registeringAgainReactivates() throws Exception {
		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());
		jdbc.update("UPDATE push_subscriptions SET is_active = FALSE");

		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT is_active FROM push_subscriptions", Boolean.class)).isTrue();
	}

	@Test
	void sharedBrowserMovesToTheLatestUser() throws Exception {
		register(OTHER, body(ENDPOINT)).andExpect(status().isNoContent());
		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());

		assertThat(count(OTHER)).isZero();
		assertThat(count(USER)).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "https://web.push.apple.com/x", "https://wns2-par02p.notify.windows.com/w/?token=x",
			"https://fcm.googleapis.com:443/fcm/send/x" })
	void acceptsEveryBrowsersPushService(String endpoint) throws Exception {
		register(USER, body(endpoint)).andExpect(status().isNoContent());
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://fcm.googleapis.com/x", "https://localhost/x", "https://169.254.169.254/latest",
			"https://fcm.googleapis.com.evil.com/x", "https://evilfcm.googleapis.com/x", "https://evil.com/.push.apple.com",
			"https://fcm.googleapis.com@evil.com/x", "https://user@fcm.googleapis.com/x",
			"https://fcm.googleapis.com:8443/x", "https://evil.com#.push.apple.com", "not a url" })
	void rejectsOtherEndpoints(String endpoint) throws Exception {
		register(USER, body(endpoint)).andExpect(status().isBadRequest());
		assertThat(count(USER)).isZero();
	}

	@Test
	void rejectsInvalidKeys() throws Exception {
		register(USER, body(ENDPOINT, "AAAA", PushKeys.AUTH)).andExpect(status().isBadRequest());
		register(USER, body(ENDPOINT, PushKeys.P256DH, "AAAA")).andExpect(status().isBadRequest());
		register(USER, "{\"endpoint\":\"" + ENDPOINT + "\"}").andExpect(status().isBadRequest());
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		register("user_missing", body(ENDPOINT)).andExpect(status().isNotFound());
	}

	@Test
	void userDeletionRemovesSubscriptions() throws Exception {
		register(USER, body(ENDPOINT)).andExpect(status().isNoContent());
		profileService.deleteFromClerk(USER);
		assertThat(count(USER)).isZero();
	}

	private static String body(String endpoint) {
		return body(endpoint, PushKeys.P256DH, PushKeys.AUTH);
	}

	private static String body(String endpoint, String p256dh, String auth) {
		return "{\"endpoint\":\"%s\",\"expirationTime\":null,\"keys\":{\"p256dh\":\"%s\",\"auth\":\"%s\"}}"
			.formatted(endpoint, p256dh, auth);
	}

	private ResultActions register(String user, String json) throws Exception {
		return mvc.perform(put(PATH).header("Authorization", "Bearer " + TestJwtConfig.token(user))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	private int count(String user) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM push_subscriptions WHERE user_id = ?", Integer.class, user);
	}

}
