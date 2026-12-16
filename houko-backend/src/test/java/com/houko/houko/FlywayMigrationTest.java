package com.houko.houko;

import java.util.List;
import java.util.Map;

import com.houko.houko.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class FlywayMigrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void recordsMigrationsInHistory() {
		List<Map<String, Object>> history = jdbc.queryForList(
				"SELECT script, success FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");

		assertThat(history).extracting(row -> row.get("script"))
			.containsExactly("V1__create_profiles_table.sql", "V2__create_deleted_users_table.sql",
					"V3__add_clerk_updated_at_to_profiles.sql", "V4__create_sports_table.sql",
					"V5__create_user_sports_table.sql", "V6__create_competitions_table.sql",
					"V7__seed_competitions.sql", "V8__create_user_competitions_table.sql");
		assertThat(history).allSatisfy(row -> assertThat(row.get("success")).isEqualTo(true));
	}

	@Test
	void seedsSupportedSports() {
		List<Map<String, Object>> sports = jdbc.queryForList("SELECT name, slug, is_active FROM sports ORDER BY slug");

		assertThat(sports).extracting(row -> row.get("slug"))
			.containsExactly("chess", "cricket", "football", "formula1");
		assertThat(sports).extracting(row -> row.get("name"))
			.containsExactly("Chess", "Cricket", "Football", "Formula 1");
		assertThat(sports).allSatisfy(row -> assertThat(row.get("is_active")).isEqualTo(true));
	}

	@Test
	void seedsCompetitionsUnderTheirSports() {
		List<Map<String, Object>> competitions = jdbc.queryForList("""
				SELECT s.slug AS sport, c.slug, c.is_active FROM competitions c JOIN sports s ON s.id = c.sport_id
				ORDER BY s.slug, c.slug
				""");

		assertThat(competitions).extracting(row -> row.get("sport") + "/" + row.get("slug"))
			.containsExactly("chess/candidates-tournament", "chess/world-chess-championship",
					"cricket/icc-cricket-world-cup", "cricket/ipl", "football/la-liga", "football/premier-league",
					"football/uefa-champions-league", "formula1/f1-world-championship");
		assertThat(competitions).allSatisfy(row -> assertThat(row.get("is_active")).isEqualTo(true));
	}

	@Test
	void createsProfilesTableWithDefaults() {
		jdbc.update("DELETE FROM profiles WHERE id = 'user_defaults'");
		jdbc.update("INSERT INTO profiles (id) VALUES ('user_defaults')");

		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM profiles WHERE id = 'user_defaults'");

		assertThat(row.get("display_name")).isNull();
		assertThat(row.get("timezone")).isEqualTo("Asia/Kolkata");
		assertThat(row.get("created_at")).isNotNull();
		assertThat(row.get("updated_at")).isNotNull();
		jdbc.update("DELETE FROM profiles WHERE id = 'user_defaults'");
	}

}
