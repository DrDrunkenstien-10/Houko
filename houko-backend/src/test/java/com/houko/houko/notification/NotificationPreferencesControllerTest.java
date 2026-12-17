package com.houko.houko.notification;

import com.houko.houko.profile.ProfileService;
import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
class NotificationPreferencesControllerTest {

	private static final String PATH = "/api/v1/me/notification-preferences";

	private static final String USER = "user_prefs";

	private static final String OTHER = "user_other";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ProfileService profileService;

	@BeforeEach
	void setUp() {
		jdbc.update("DELETE FROM profiles");
		jdbc.update("DELETE FROM deleted_users");
		profileService.upsertFromClerk(USER, "Ada", null);
		profileService.upsertFromClerk(OTHER, "Bob", null);
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
		mvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
	}

	@Test
	void everythingIsOnByDefault() throws Exception {
		expect(getPreferences(USER), true, true, true);
	}

	@Test
	void savesPreferencesForThisUserOnly() throws Exception {
		expect(putPreferences(USER, body(true, false, true)), true, false, true);

		expect(getPreferences(USER), true, false, true);
		expect(getPreferences(OTHER), true, true, true);
	}

	@Test
	void rejectsMissingField() throws Exception {
		putPreferences(USER, "{\"pushEnabled\":false}").andExpect(status().isBadRequest());
		expect(getPreferences(USER), true, true, true);
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		getPreferences("user_missing").andExpect(status().isNotFound());
		putPreferences("user_missing", body(true, true, true)).andExpect(status().isNotFound());
	}

	@Test
	void userDeletionRemovesPreferences() {
		profileService.deleteFromClerk(USER);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_notification_preferences", Integer.class)).isEqualTo(1);
	}

	private static String body(boolean push, boolean reminder1h, boolean reminder24h) {
		return "{\"pushEnabled\":%s,\"reminder1hEnabled\":%s,\"reminder24hEnabled\":%s}".formatted(push, reminder1h,
				reminder24h);
	}

	private static void expect(ResultActions result, boolean push, boolean reminder1h, boolean reminder24h)
			throws Exception {
		result.andExpect(status().isOk())
			.andExpect(jsonPath("$.pushEnabled").value(push))
			.andExpect(jsonPath("$.reminder1hEnabled").value(reminder1h))
			.andExpect(jsonPath("$.reminder24hEnabled").value(reminder24h));
	}

	private ResultActions getPreferences(String user) throws Exception {
		return mvc.perform(get(PATH).header("Authorization", "Bearer " + TestJwtConfig.token(user)));
	}

	private ResultActions putPreferences(String user, String json) throws Exception {
		return mvc.perform(put(PATH).header("Authorization", "Bearer " + TestJwtConfig.token(user))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

}
