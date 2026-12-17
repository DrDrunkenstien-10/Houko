package com.houko.houko.auth.webhook;

import java.sql.Timestamp;
import java.time.Instant;

import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.SvixSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static com.houko.houko.support.SvixSigner.TEST_SECRET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ClerkWebhookTest {

	private static final String USER = "user_hook";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void clean() {
		jdbc.update("DELETE FROM profiles");
		jdbc.update("DELETE FROM deleted_users");
	}

	@Test
	void userCreatedCreatesProfileAndRedeliveryIsHarmless() throws Exception {
		String body = userEvent("user.created", "Ada", "Lovelace", null);

		deliver("msg_1", body).andExpect(status().isNoContent());
		deliver("msg_1", body).andExpect(status().isNoContent());

		assertThat(count()).isEqualTo(1);
		assertThat(displayName()).isEqualTo("Ada Lovelace");
		assertThat(jdbc.queryForObject("SELECT timezone FROM profiles WHERE id = ?", String.class, USER))
			.isEqualTo("Asia/Kolkata");
	}

	@Test
	void userCreatedAddsDefaultNotificationPreferencesAndLaterEventsKeepChanges() throws Exception {
		deliver("msg_18", userEvent("user.created", "Ada", "Lovelace", null)).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("""
				SELECT push_enabled AND reminder_1h_enabled AND reminder_24h_enabled
				FROM user_notification_preferences WHERE user_id = ?
				""", Boolean.class, USER)).isTrue();

		jdbc.update("UPDATE user_notification_preferences SET push_enabled = FALSE WHERE user_id = ?", USER);
		deliver("msg_19", userEvent("user.updated", "Ada", "Byron", null)).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT push_enabled FROM user_notification_preferences WHERE user_id = ?",
				Boolean.class, USER)).isFalse();
	}

	@Test
	void userUpdatedChangesDisplayNameButKeepsTimezone() throws Exception {
		jdbc.update("INSERT INTO profiles (id, display_name, timezone) VALUES (?, 'Old', 'Europe/London')", USER);

		deliver("msg_2", userEvent("user.updated", null, null, "ada_l")).andExpect(status().isNoContent());

		assertThat(displayName()).isEqualTo("ada_l");
		assertThat(jdbc.queryForObject("SELECT timezone FROM profiles WHERE id = ?", String.class, USER))
			.isEqualTo("Europe/London");
	}

	@Test
	void userDeletedRemovesProfileAndRepeatIsHarmless() throws Exception {
		jdbc.update("INSERT INTO profiles (id) VALUES (?)", USER);

		deliver("msg_3", deletedEvent()).andExpect(status().isNoContent());
		deliver("msg_3", deletedEvent()).andExpect(status().isNoContent());

		assertThat(count()).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM deleted_users WHERE user_id = ?", Integer.class, USER))
			.isEqualTo(1);
	}

	@Test
	void updateDeliveredAfterDeleteDoesNotRecreateProfile() throws Exception {
		deliver("msg_6", userEvent("user.created", "Ada", "Lovelace", null)).andExpect(status().isNoContent());
		deliver("msg_7", deletedEvent()).andExpect(status().isNoContent());

		deliver("msg_8", userEvent("user.updated", "Ada", "Byron", null)).andExpect(status().isNoContent());

		assertThat(count()).isZero();
	}

	@Test
	void createDeliveredAfterDeleteDoesNotRecreateProfile() throws Exception {
		deliver("msg_9", deletedEvent()).andExpect(status().isNoContent());

		deliver("msg_10", userEvent("user.created", "Ada", "Lovelace", null)).andExpect(status().isNoContent());

		assertThat(count()).isZero();
	}

	@Test
	void rejectionReturnsProblemDetails() throws Exception {
		String timestamp = String.valueOf(Instant.now().getEpochSecond());
		mvc.perform(post("/api/v1/webhooks/clerk").contentType(MediaType.APPLICATION_JSON)
			.header("svix-id", "msg_11")
			.header("svix-timestamp", timestamp)
			.header("svix-signature", "v1,bm90LXRoZS1yaWdodC1zaWc=")
			.content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("No matching Svix signature"));
	}

	@Test
	void appliesNewerEventAndStoresClerkTimestamp() throws Exception {
		deliver("msg_12", userEvent("user.created", "Ada", "Lovelace", null, 1_000L)).andExpect(status().isNoContent());
		deliver("msg_13", userEvent("user.updated", "Ada", "Byron", null, 2_000L)).andExpect(status().isNoContent());

		assertThat(displayName()).isEqualTo("Ada Byron");
		assertThat(clerkUpdatedAt()).isEqualTo(Instant.ofEpochMilli(2_000L));
	}

	@Test
	void ignoresEventOlderThanStoredOne() throws Exception {
		deliver("msg_14", userEvent("user.updated", "Ada", "Byron", null, 2_000L)).andExpect(status().isNoContent());

		deliver("msg_15", userEvent("user.created", "Ada", "Lovelace", null, 1_000L)).andExpect(status().isNoContent());

		assertThat(displayName()).isEqualTo("Ada Byron");
		assertThat(clerkUpdatedAt()).isEqualTo(Instant.ofEpochMilli(2_000L));
	}

	@Test
	void eventWithoutTimestampAppliesButKeepsStoredTimestamp() throws Exception {
		deliver("msg_16", userEvent("user.created", "Ada", "Lovelace", null, 2_000L)).andExpect(status().isNoContent());

		deliver("msg_17", userEvent("user.updated", "Ada", "Byron", null)).andExpect(status().isNoContent());

		assertThat(displayName()).isEqualTo("Ada Byron");
		assertThat(clerkUpdatedAt()).isEqualTo(Instant.ofEpochMilli(2_000L));
	}

	@Test
	void ignoresUnrelatedEventTypes() throws Exception {
		deliver("msg_4", "{\"type\":\"session.created\",\"data\":{\"id\":\"sess_1\"}}")
			.andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM profiles", Integer.class)).isZero();
	}

	@Test
	void rejectsBadSignatureWithoutWriting() throws Exception {
		String body = userEvent("user.created", "Ada", "Lovelace", null);
		String timestamp = String.valueOf(Instant.now().getEpochSecond());

		mvc.perform(post("/api/v1/webhooks/clerk").contentType(MediaType.APPLICATION_JSON)
			.header("svix-id", "msg_5")
			.header("svix-timestamp", timestamp)
			.header("svix-signature", "v1,bm90LXRoZS1yaWdodC1zaWc=")
			.content(body)).andExpect(status().isBadRequest());

		assertThat(count()).isZero();
	}

	private ResultActions deliver(String msgId, String body) throws Exception {
		String timestamp = String.valueOf(Instant.now().getEpochSecond());
		return mvc.perform(post("/api/v1/webhooks/clerk").contentType(MediaType.APPLICATION_JSON)
			.header("svix-id", msgId)
			.header("svix-timestamp", timestamp)
			.header("svix-signature", SvixSigner.sign(TEST_SECRET, msgId, timestamp, body))
			.content(body));
	}

	private static String userEvent(String type, String first, String last, String username) {
		return userEvent(type, first, last, username, null);
	}

	/** {@code updatedAtMillis} null leaves updated_at out of the payload. */
	private static String userEvent(String type, String first, String last, String username, Long updatedAtMillis) {
		String updatedAt = (updatedAtMillis == null) ? "" : ",\"updated_at\":" + updatedAtMillis;
		return """
				{"type":"%s","object":"event","data":{"id":"%s","object":"user",\
				"first_name":%s,"last_name":%s,"username":%s,"email_addresses":[]%s}}"""
			.formatted(type, USER, json(first), json(last), json(username), updatedAt);
	}

	private static String deletedEvent() {
		return "{\"type\":\"user.deleted\",\"data\":{\"id\":\"" + USER + "\",\"deleted\":true}}";
	}

	private static String json(String value) {
		return value == null ? "null" : "\"" + value + "\"";
	}

	private int count() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM profiles WHERE id = ?", Integer.class, USER);
	}

	private Instant clerkUpdatedAt() {
		return jdbc.queryForObject("SELECT clerk_updated_at FROM profiles WHERE id = ?", Timestamp.class, USER).toInstant();
	}

	private String displayName() {
		return jdbc.queryForObject("SELECT display_name FROM profiles WHERE id = ?", String.class, USER);
	}

}
