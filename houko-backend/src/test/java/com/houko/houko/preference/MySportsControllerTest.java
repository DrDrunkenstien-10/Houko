package com.houko.houko.preference;

import java.sql.Timestamp;
import java.time.Instant;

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
class MySportsControllerTest {

	private static final String USER = "user_sports";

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
	}

	@AfterEach
	void restoreSports() {
		jdbc.update("UPDATE sports SET is_active = TRUE");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/me/sports")).andExpect(status().isUnauthorized());
		mvc.perform(put("/api/v1/me/sports").contentType(MediaType.APPLICATION_JSON).content("{\"sports\":[\"chess\"]}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void returnsEmptySelectionForNewUser() throws Exception {
		getSports(USER).andExpect(status().isOk()).andExpect(jsonPath("$.sports").value(empty()));
	}

	@Test
	void savesAndReturnsSelection() throws Exception {
		putSports(USER, "[\"football\", \"cricket\"]").andExpect(status().isOk())
			.andExpect(jsonPath("$.sports[*].slug").value(contains("cricket", "football")))
			.andExpect(jsonPath("$.sports[0].name").value("Cricket"))
			.andExpect(jsonPath("$.sports[0].id").exists());

		getSports(USER).andExpect(status().isOk())
			.andExpect(jsonPath("$.sports[*].slug").value(contains("cricket", "football")));
	}

	@Test
	void replacesSelectionAndKeepsTimeOfRetainedSport() throws Exception {
		putSports(USER, "[\"cricket\", \"football\"]").andExpect(status().isOk());
		jdbc.update("UPDATE user_sports SET created_at = '2026-01-01T00:00:00Z' WHERE user_id = ?", USER);

		putSports(USER, "[\"football\", \"chess\"]").andExpect(status().isOk())
			.andExpect(jsonPath("$.sports[*].slug").value(contains("chess", "football")));

		Timestamp original = Timestamp.from(Instant.parse("2026-01-01T00:00:00Z"));
		assertThat(createdAt("football")).isEqualTo(original);
		assertThat(createdAt("chess")).isAfter(original);
		getSports(USER).andExpect(jsonPath("$.sports[*].slug").value(contains("chess", "football")));
	}

	@Test
	void repeatingTheSameSelectionIsIdempotent() throws Exception {
		putSports(USER, "[\"chess\"]").andExpect(status().isOk());
		putSports(USER, "[\"chess\"]").andExpect(status().isOk())
			.andExpect(jsonPath("$.sports[*].slug").value(contains("chess")));
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void ignoresDuplicateSlugs() throws Exception {
		putSports(USER, "[\"chess\", \"chess\", \"formula1\"]").andExpect(status().isOk())
			.andExpect(jsonPath("$.sports[*].slug").value(contains("chess", "formula1")));
		assertThat(rowCount(USER)).isEqualTo(2);
	}

	@Test
	void rejectsEmptySelection() throws Exception {
		putSports(USER, "[\"chess\"]").andExpect(status().isOk());
		putSports(USER, "[]").andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
		assertThat(rowCount(USER)).isEqualTo(1);
	}

	@Test
	void rejectsMissingField() throws Exception {
		mvc.perform(put("/api/v1/me/sports").header("Authorization", bearer(USER))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}")).andExpect(status().isBadRequest());
	}

	@Test
	void rejectsBlankSlug() throws Exception {
		putSports(USER, "[\" \"]").andExpect(status().isBadRequest());
	}

	@Test
	void rejectsUnknownSportAndChangesNothing() throws Exception {
		putSports(USER, "[\"chess\"]").andExpect(status().isOk());
		putSports(USER, "[\"cricket\", \"curling\"]").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.detail").value(containsString("curling")));
		getSports(USER).andExpect(jsonPath("$.sports[*].slug").value(contains("chess")));
	}

	@Test
	void rejectsInactiveSport() throws Exception {
		jdbc.update("UPDATE sports SET is_active = FALSE WHERE slug = 'chess'");
		putSports(USER, "[\"chess\"]").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString("chess")));
	}

	@Test
	void returns404WhenProfileNotYetCreated() throws Exception {
		putSports("user_missing", "[\"chess\"]").andExpect(status().isNotFound());
	}

	@Test
	void doesNotTouchOtherUsers() throws Exception {
		putSports(OTHER, "[\"cricket\"]").andExpect(status().isOk());
		putSports(USER, "[\"chess\"]").andExpect(status().isOk());

		getSports(OTHER).andExpect(jsonPath("$.sports[*].slug").value(contains("cricket")));
		getSports(USER).andExpect(jsonPath("$.sports[*].slug").value(contains("chess")));
	}

	@Test
	void droppingASportUnfollowsItsCompetitions() throws Exception {
		putSports(USER, "[\"cricket\", \"football\"]").andExpect(status().isOk());
		jdbc.update("""
				INSERT INTO user_competitions (user_id, competition_id)
				SELECT ?, id FROM competitions WHERE slug IN ('ipl', 'la-liga')
				""", USER);
		jdbc.update("""
				INSERT INTO user_competitions (user_id, competition_id)
				SELECT ?, id FROM competitions WHERE slug = 'ipl'
				""", OTHER);

		putSports(USER, "[\"football\", \"chess\"]").andExpect(status().isOk());

		assertThat(jdbc.queryForList("""
				SELECT c.slug FROM user_competitions uc JOIN competitions c ON c.id = uc.competition_id
				WHERE uc.user_id = ?
				""", String.class, USER)).containsExactly("la-liga");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_competitions WHERE user_id = ?", Integer.class,
				OTHER)).isEqualTo(1);
	}

	@Test
	void droppingASportUnfollowsItsTeamsAndPlayers() throws Exception {
		putSports(USER, "[\"cricket\", \"football\"]").andExpect(status().isOk());
		jdbc.update("""
				INSERT INTO user_follows (user_id, entity_id)
				SELECT ?, id FROM entities WHERE name IN ('Mumbai Indians', 'Barcelona')
				""", USER);

		putSports(USER, "[\"football\"]").andExpect(status().isOk());

		assertThat(jdbc.queryForList("""
				SELECT e.name FROM user_follows uf JOIN entities e ON e.id = uf.entity_id WHERE uf.user_id = ?
				""", String.class, USER)).containsExactly("Barcelona");
	}

	@Test
	void userDeletionRemovesSelection() throws Exception {
		putSports(USER, "[\"chess\", \"football\"]").andExpect(status().isOk());

		profileService.deleteFromClerk(USER);

		assertThat(rowCount(USER)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sports", Integer.class)).isEqualTo(4);
	}

	private ResultActions getSports(String user) throws Exception {
		return mvc.perform(get("/api/v1/me/sports").header("Authorization", bearer(user)));
	}

	private ResultActions putSports(String user, String sportsJson) throws Exception {
		return mvc.perform(put("/api/v1/me/sports").header("Authorization", bearer(user))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"sports\":" + sportsJson + "}"));
	}

	private Timestamp createdAt(String slug) {
		return jdbc.queryForObject("""
				SELECT us.created_at FROM user_sports us JOIN sports s ON s.id = us.sport_id
				WHERE us.user_id = ? AND s.slug = ?
				""", Timestamp.class, USER, slug);
	}

	private int rowCount(String user) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM user_sports WHERE user_id = ?", Integer.class, user);
	}

	private static String bearer(String user) {
		return "Bearer " + TestJwtConfig.token(user);
	}

}
