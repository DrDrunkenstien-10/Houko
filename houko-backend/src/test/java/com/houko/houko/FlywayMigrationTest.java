package com.houko.houko;

import java.util.List;
import java.util.Map;

import com.houko.houko.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
					"V7__seed_competitions.sql", "V8__create_user_competitions_table.sql", "V9__create_seasons_table.sql",
					"V10__create_entities_table.sql", "V11__create_competition_entities_table.sql",
					"V12__seed_seasons_and_entities.sql", "V13__create_user_follows_table.sql",
					"V14__create_events_table.sql", "V15__create_event_participants_table.sql",
					"V16__create_user_notification_preferences_table.sql",
					"V17__index_user_competitions_by_competition.sql", "V18__create_push_subscriptions_table.sql",
					"V19__create_notification_jobs_table.sql", "V20__create_notification_history_table.sql");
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
	void seedsOneCurrentSeasonPerCompetition() {
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM competitions c
				WHERE (SELECT COUNT(*) FROM seasons s WHERE s.competition_id = c.id AND s.is_current) = 1
				""", Integer.class)).isEqualTo(8);
	}

	@Test
	void seedsEveryEntityIntoACurrentSeason() {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM entities", Integer.class)).isEqualTo(31);
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM entities e WHERE NOT EXISTS (
				    SELECT 1 FROM competition_entities ce JOIN seasons s ON s.id = ce.season_id
				    WHERE ce.entity_id = e.id AND s.is_current)
				""", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM competition_entities", Integer.class)).isEqualTo(36);
	}

	@Test
	void rejectsCrossSportMembership() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO competition_entities (competition_id, entity_id, sport_id)
				SELECT c.id, e.id, c.sport_id FROM competitions c, entities e
				WHERE c.slug = 'ipl' AND e.name = 'Barcelona'
				""")).isInstanceOf(DataAccessException.class);
	}

	@Test
	void rejectsMembershipInAnotherCompetitionsSeason() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO competition_entities (competition_id, season_id, entity_id, sport_id)
				SELECT c.id, s.id, e.id, c.sport_id FROM competitions c, seasons s, entities e
				WHERE c.slug = 'la-liga' AND s.name = 'Premier League 2026/27' AND e.name = 'Chelsea'
				""")).isInstanceOf(DataAccessException.class);
	}

	@Test
	void rejectsDuplicateSeasonIndependentMembership() {
		String insert = """
				INSERT INTO competition_entities (competition_id, entity_id, sport_id)
				SELECT c.id, e.id, c.sport_id FROM competitions c, entities e
				WHERE c.slug = 'la-liga' AND e.name = 'Chelsea'
				""";
		try {
			jdbc.update(insert);
			assertThatThrownBy(() -> jdbc.update(insert)).isInstanceOf(DataAccessException.class);
		}
		finally {
			jdbc.update("DELETE FROM competition_entities WHERE season_id IS NULL");
		}
	}

	@Test
	void rejectsASecondCurrentSeason() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO seasons (competition_id, name, is_current)
				SELECT id, 'IPL 2027', TRUE FROM competitions WHERE slug = 'ipl'
				""")).isInstanceOf(DataAccessException.class);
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
