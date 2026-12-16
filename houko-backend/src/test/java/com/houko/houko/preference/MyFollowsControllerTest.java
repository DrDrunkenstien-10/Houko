package com.houko.houko.preference;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.houko.houko.profile.ProfileService;
import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class MyFollowsControllerTest {

	private static final String USER = "user_follows";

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
		jdbc.update("INSERT INTO profiles (id) VALUES (?), (?)", USER, OTHER);
		for (String user : List.of(USER, OTHER)) {
			jdbc.update("""
					INSERT INTO user_sports (user_id, sport_id)
					SELECT ?, id FROM sports WHERE slug IN ('football', 'formula1')
					""", user);
		}
	}

	@AfterEach
	void restoreEntities() {
		jdbc.update("UPDATE entities SET is_active = TRUE");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/me/follows")).andExpect(status().isUnauthorized());
		mvc.perform(put("/api/v1/me/follows").contentType(MediaType.APPLICATION_JSON).content("{\"entityIds\":[]}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void returnsNoFollowsForNewUser() throws Exception {
		getFollows(USER).andExpect(status().isOk()).andExpect(jsonPath("$.follows").value(empty()));
	}

	@Test
	void savesAndReturnsFollows() throws Exception {
		putFollows(USER, id("Max Verstappen"), id("Barcelona")).andExpect(status().isOk())
			.andExpect(jsonPath("$.follows[*].name").value(contains("Barcelona", "Max Verstappen")))
			.andExpect(jsonPath("$.follows[0].sportSlug").value("football"))
			.andExpect(jsonPath("$.follows[0].type").value("TEAM"))
			.andExpect(jsonPath("$.follows[1].type").value("PERSON"));

		getFollows(USER).andExpect(jsonPath("$.follows[*].name").value(contains("Barcelona", "Max Verstappen")));
	}

	@Test
	void replacesFollowsAndKeepsTimeOfRetainedOne() throws Exception {
		putFollows(USER, id("Barcelona"), id("Arsenal")).andExpect(status().isOk());
		jdbc.update("UPDATE user_follows SET created_at = '2026-01-01T00:00:00Z' WHERE user_id = ?", USER);

		putFollows(USER, id("Barcelona"), id("Lando Norris")).andExpect(status().isOk())
			.andExpect(jsonPath("$.follows[*].name").value(contains("Barcelona", "Lando Norris")));

		Timestamp original = Timestamp.from(Instant.parse("2026-01-01T00:00:00Z"));
		assertThat(createdAt("Barcelona")).isEqualTo(original);
		assertThat(createdAt("Lando Norris")).isAfter(original);
		assertThat(rowCount(USER)).isEqualTo(2);
	}

	@Test
	void repeatingTheSameFollowsIsIdempotent() throws Exception {
		putFollows(USER, id("Barcelona"), id("Barcelona")).andExpect(status().isOk());
		putFollows(USER, id("Barcelona")).andExpect(status().isOk());
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void emptyListUnfollowsEverything() throws Exception {
		putFollows(USER, id("Barcelona"), id("Max Verstappen")).andExpect(status().isOk());

		putFollows(USER).andExpect(status().isOk()).andExpect(jsonPath("$.follows").value(empty()));

		assertThat(rowCount(USER)).isZero();
	}

	@Test
	void rejectsMissingField() throws Exception {
		putJson(USER, "{}").andExpect(status().isBadRequest());
	}

	@Test
	void rejectsUnknownOrInactiveEntity() throws Exception {
		UUID unknown = UUID.randomUUID();
		putFollows(USER, id("Barcelona"), unknown).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString(unknown.toString())));

		jdbc.update("UPDATE entities SET is_active = FALSE WHERE name = 'Arsenal'");
		putFollows(USER, id("Arsenal")).andExpect(status().isBadRequest());
		assertThat(rowCount(USER)).isZero();
	}

	@Test
	void rejectsEntityOutsideSelectedSportsAndChangesNothing() throws Exception {
		putFollows(USER, id("Barcelona")).andExpect(status().isOk());

		putFollows(USER, id("Arsenal"), id("Gukesh Dommaraju")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString("Gukesh Dommaraju")));

		getFollows(USER).andExpect(jsonPath("$.follows[*].name").value(contains("Barcelona")));
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		putFollows("user_missing").andExpect(status().isNotFound());
	}

	@Test
	void unfollowingACompetitionKeepsFollows() throws Exception {
		jdbc.update("""
				INSERT INTO user_competitions (user_id, competition_id)
				SELECT ?, id FROM competitions WHERE slug IN ('la-liga', 'premier-league')
				""", USER);
		putFollows(USER, id("Barcelona")).andExpect(status().isOk());

		mvc.perform(put("/api/v1/me/competitions").header("Authorization", bearer(USER))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"competitionIds\":[\"" + competitionId("premier-league") + "\"]}")).andExpect(status().isOk());

		getFollows(USER).andExpect(jsonPath("$.follows[*].name").value(contains("Barcelona")));
	}

	@Test
	void doesNotTouchOtherUsers() throws Exception {
		putFollows(OTHER, id("Arsenal")).andExpect(status().isOk());
		putFollows(USER, id("Barcelona")).andExpect(status().isOk());
		putFollows(USER).andExpect(status().isOk());

		getFollows(OTHER).andExpect(jsonPath("$.follows[*].name").value(contains("Arsenal")));
	}

	@Test
	void userDeletionRemovesFollows() throws Exception {
		putFollows(USER, id("Barcelona")).andExpect(status().isOk());

		profileService.deleteFromClerk(USER);

		assertThat(rowCount(USER)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM entities WHERE name = 'Barcelona'", Integer.class))
			.isEqualTo(1);
	}

	private UUID id(String entityName) {
		return jdbc.queryForObject("SELECT id FROM entities WHERE name = ?", UUID.class, entityName);
	}

	private UUID competitionId(String slug) {
		return jdbc.queryForObject("SELECT id FROM competitions WHERE slug = ?", UUID.class, slug);
	}

	private ResultActions getFollows(String user) throws Exception {
		return mvc.perform(get("/api/v1/me/follows").header("Authorization", bearer(user)));
	}

	private ResultActions putFollows(String user, UUID... ids) throws Exception {
		List<String> quoted = Arrays.stream(ids).map(id -> "\"" + id + "\"").toList();
		return putJson(user, "{\"entityIds\":[" + String.join(",", quoted) + "]}");
	}

	private ResultActions putJson(String user, String json) throws Exception {
		return mvc.perform(put("/api/v1/me/follows").header("Authorization", bearer(user))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	private Timestamp createdAt(String entityName) {
		return jdbc.queryForObject("""
				SELECT uf.created_at FROM user_follows uf JOIN entities e ON e.id = uf.entity_id
				WHERE uf.user_id = ? AND e.name = ?
				""", Timestamp.class, USER, entityName);
	}

	private int rowCount(String user) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM user_follows WHERE user_id = ?", Integer.class, user);
	}

	private static String bearer(String user) {
		return "Bearer " + TestJwtConfig.token(user);
	}

}
