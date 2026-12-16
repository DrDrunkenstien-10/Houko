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
class MyCompetitionsControllerTest {

	private static final String USER = "user_comps";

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
		selectSports(USER, "cricket", "football");
		selectSports(OTHER, "cricket", "football");
	}

	@AfterEach
	void restoreCompetitions() {
		jdbc.update("UPDATE competitions SET is_active = TRUE");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/me/competitions")).andExpect(status().isUnauthorized());
		mvc.perform(put("/api/v1/me/competitions").contentType(MediaType.APPLICATION_JSON)
			.content("{\"competitionIds\":[\"" + id("ipl") + "\"]}")).andExpect(status().isUnauthorized());
	}

	@Test
	void returnsEmptySelectionForNewUser() throws Exception {
		getCompetitions(USER).andExpect(status().isOk()).andExpect(jsonPath("$.competitions").value(empty()));
	}

	@Test
	void savesAndReturnsSelection() throws Exception {
		putCompetitions(USER, id("la-liga"), id("ipl")).andExpect(status().isOk())
			.andExpect(jsonPath("$.competitions[*].slug").value(contains("ipl", "la-liga")))
			.andExpect(jsonPath("$.competitions[0].sportSlug").value("cricket"))
			.andExpect(jsonPath("$.competitions[0].name").value("Indian Premier League"));

		getCompetitions(USER).andExpect(jsonPath("$.competitions[*].slug").value(contains("ipl", "la-liga")));
	}

	@Test
	void replacesSelectionAndKeepsTimeOfRetainedCompetition() throws Exception {
		putCompetitions(USER, id("ipl"), id("la-liga")).andExpect(status().isOk());
		jdbc.update("UPDATE user_competitions SET created_at = '2026-01-01T00:00:00Z' WHERE user_id = ?", USER);

		putCompetitions(USER, id("la-liga"), id("premier-league")).andExpect(status().isOk())
			.andExpect(jsonPath("$.competitions[*].slug").value(contains("la-liga", "premier-league")));

		Timestamp original = Timestamp.from(Instant.parse("2026-01-01T00:00:00Z"));
		assertThat(createdAt("la-liga")).isEqualTo(original);
		assertThat(createdAt("premier-league")).isAfter(original);
		assertThat(rowCount(USER)).isEqualTo(2);
	}

	@Test
	void repeatingTheSameSelectionIsIdempotent() throws Exception {
		putCompetitions(USER, id("ipl")).andExpect(status().isOk());
		putCompetitions(USER, id("ipl")).andExpect(status().isOk());
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void ignoresDuplicateIds() throws Exception {
		putCompetitions(USER, id("ipl"), id("ipl")).andExpect(status().isOk())
			.andExpect(jsonPath("$.competitions[*].slug").value(contains("ipl")));
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void rejectsEmptySelection() throws Exception {
		putCompetitions(USER, id("ipl")).andExpect(status().isOk());
		putJson(USER, "{\"competitionIds\":[]}").andExpect(status().isBadRequest());
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void rejectsMissingField() throws Exception {
		putJson(USER, "{}").andExpect(status().isBadRequest());
	}

	@Test
	void rejectsUnknownCompetition() throws Exception {
		UUID unknown = UUID.randomUUID();
		putCompetitions(USER, id("ipl"), unknown).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString(unknown.toString())));
		assertThat(rowCount(USER)).isZero();
	}

	@Test
	void rejectsInactiveCompetition() throws Exception {
		jdbc.update("UPDATE competitions SET is_active = FALSE WHERE slug = 'ipl'");
		putCompetitions(USER, id("ipl")).andExpect(status().isBadRequest());
	}

	@Test
	void rejectsCompetitionOutsideSelectedSportsAndChangesNothing() throws Exception {
		putCompetitions(USER, id("ipl")).andExpect(status().isOk());

		putCompetitions(USER, id("la-liga"), id("candidates-tournament")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString("Candidates Tournament")));

		getCompetitions(USER).andExpect(jsonPath("$.competitions[*].slug").value(contains("ipl")));
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		putCompetitions("user_missing", id("ipl")).andExpect(status().isNotFound());
	}

	@Test
	void doesNotTouchOtherUsers() throws Exception {
		putCompetitions(OTHER, id("ipl")).andExpect(status().isOk());
		putCompetitions(USER, id("la-liga")).andExpect(status().isOk());

		getCompetitions(OTHER).andExpect(jsonPath("$.competitions[*].slug").value(contains("ipl")));
		getCompetitions(USER).andExpect(jsonPath("$.competitions[*].slug").value(contains("la-liga")));
	}

	@Test
	void userDeletionRemovesSelection() throws Exception {
		putCompetitions(USER, id("ipl"), id("la-liga")).andExpect(status().isOk());

		profileService.deleteFromClerk(USER);

		assertThat(rowCount(USER)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM competitions", Integer.class)).isEqualTo(8);
	}

	private void selectSports(String user, String... slugs) {
		for (String slug : slugs) {
			jdbc.update("INSERT INTO user_sports (user_id, sport_id) SELECT ?, id FROM sports WHERE slug = ?", user,
					slug);
		}
	}

	private UUID id(String competitionSlug) {
		return jdbc.queryForObject("SELECT id FROM competitions WHERE slug = ?", UUID.class, competitionSlug);
	}

	private ResultActions getCompetitions(String user) throws Exception {
		return mvc.perform(get("/api/v1/me/competitions").header("Authorization", bearer(user)));
	}

	private ResultActions putCompetitions(String user, UUID... ids) throws Exception {
		List<String> quoted = Arrays.stream(ids).map(id -> "\"" + id + "\"").toList();
		return putJson(user, "{\"competitionIds\":[" + String.join(",", quoted) + "]}");
	}

	private ResultActions putJson(String user, String json) throws Exception {
		return mvc.perform(put("/api/v1/me/competitions").header("Authorization", bearer(user))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	private Timestamp createdAt(String competitionSlug) {
		return jdbc.queryForObject("""
				SELECT uc.created_at FROM user_competitions uc JOIN competitions c ON c.id = uc.competition_id
				WHERE uc.user_id = ? AND c.slug = ?
				""", Timestamp.class, USER, competitionSlug);
	}

	private int rowCount(String user) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM user_competitions WHERE user_id = ?", Integer.class, user);
	}

	private static String bearer(String user) {
		return "Bearer " + TestJwtConfig.token(user);
	}

}
