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
					"V3__add_clerk_updated_at_to_profiles.sql");
		assertThat(history).allSatisfy(row -> assertThat(row.get("success")).isEqualTo(true));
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
