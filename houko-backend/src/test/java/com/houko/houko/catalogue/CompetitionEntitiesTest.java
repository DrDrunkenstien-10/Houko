package com.houko.houko.catalogue;

import java.util.UUID;

import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class CompetitionEntitiesTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@AfterEach
	void restore() {
		jdbc.update("""
				DELETE FROM competition_entities
				WHERE season_id IN (SELECT id FROM seasons WHERE NOT is_current)
				""");
		jdbc.update("DELETE FROM seasons WHERE NOT is_current");
		jdbc.update("UPDATE entities SET is_active = TRUE");
		jdbc.update("UPDATE competitions SET is_active = TRUE");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/competitions/entities").param("competition", id("ipl").toString()))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void groupsCurrentEntitiesByCompetition() throws Exception {
		entities(id("uefa-champions-league"), id("la-liga")).andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[0].competitionId").value(id("la-liga").toString()))
			.andExpect(jsonPath("$[0].entities[*].name")
				.value(contains("Athletic Club", "Atlético Madrid", "Barcelona", "Real Madrid")))
			.andExpect(jsonPath("$[1].competitionId").value(id("uefa-champions-league").toString()))
			.andExpect(jsonPath("$[1].entities[*].name").value(contains("Arsenal", "Barcelona", "Bayern Munich",
					"Liverpool", "Manchester City", "Real Madrid")))
			.andExpect(jsonPath("$[0].entities[2].sportSlug").value("football"))
			.andExpect(jsonPath("$[0].entities[2].type").value("TEAM"))
			.andExpect(jsonPath("$[0].entities[2].country").value("Spain"));
	}

	@Test
	void listsPeople() throws Exception {
		entities(id("f1-world-championship")).andExpect(jsonPath("$[0].entities", hasSize(6)))
			.andExpect(jsonPath("$[0].entities[0].name").value("Charles Leclerc"))
			.andExpect(jsonPath("$[0].entities[0].type").value("PERSON"));
	}

	@Test
	void excludesMembersOfPastSeasons() throws Exception {
		jdbc.update("INSERT INTO seasons (competition_id, name) VALUES (?, 'La Liga 2025/26')", id("la-liga"));
		jdbc.update("""
				INSERT INTO competition_entities (competition_id, season_id, entity_id, sport_id)
				SELECT c.id, s.id, e.id, c.sport_id FROM competitions c
				JOIN seasons s ON s.competition_id = c.id AND s.name = 'La Liga 2025/26'
				JOIN entities e ON e.name = 'Bayern Munich'
				WHERE c.slug = 'la-liga'
				""");

		entities(id("la-liga")).andExpect(jsonPath("$[0].entities[*].name")
			.value(contains("Athletic Club", "Atlético Madrid", "Barcelona", "Real Madrid")));
	}

	@Test
	void excludesInactiveEntities() throws Exception {
		jdbc.update("UPDATE entities SET is_active = FALSE WHERE name = 'Barcelona'");
		entities(id("la-liga")).andExpect(jsonPath("$[0].entities[*].name")
			.value(contains("Athletic Club", "Atlético Madrid", "Real Madrid")));
	}

	@Test
	void requiresACompetition() throws Exception {
		mvc.perform(get("/api/v1/competitions/entities").header("Authorization", bearer()))
			.andExpect(status().isBadRequest());
	}

	@Test
	void rejectsUnknownOrInactiveCompetition() throws Exception {
		UUID unknown = UUID.randomUUID();
		entities(unknown).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString(unknown.toString())));

		jdbc.update("UPDATE competitions SET is_active = FALSE WHERE slug = 'ipl'");
		entities(id("ipl")).andExpect(status().isBadRequest());
	}

	private ResultActions entities(UUID... competitionIds) throws Exception {
		var request = get("/api/v1/competitions/entities").header("Authorization", bearer());
		for (UUID id : competitionIds) {
			request.param("competition", id.toString());
		}
		return mvc.perform(request);
	}

	private UUID id(String competitionSlug) {
		return jdbc.queryForObject("SELECT id FROM competitions WHERE slug = ?", UUID.class, competitionSlug);
	}

	private static String bearer() {
		return "Bearer " + TestJwtConfig.token("user_any");
	}

}
