package com.houko.houko.catalogue;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class CompetitionControllerTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@AfterEach
	void restore() {
		jdbc.update("UPDATE competitions SET is_active = TRUE");
		jdbc.update("UPDATE sports SET is_active = TRUE");
	}

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/competitions")).andExpect(status().isUnauthorized());
	}

	@Test
	void listsAllCompetitionsBySportThenName() throws Exception {
		list("").andExpect(status().isOk())
			.andExpect(jsonPath("$[*].slug").value(contains("candidates-tournament", "world-chess-championship",
					"icc-cricket-world-cup", "ipl", "la-liga", "premier-league", "uefa-champions-league",
					"f1-world-championship")))
			.andExpect(jsonPath("$[0].sportSlug").value("chess"))
			.andExpect(jsonPath("$[0].name").value("Candidates Tournament"))
			.andExpect(jsonPath("$[0].id").exists());
	}

	@Test
	void filtersBySport() throws Exception {
		list("?sport=formula1&sport=cricket").andExpect(status().isOk())
			.andExpect(jsonPath("$[*].slug").value(contains("icc-cricket-world-cup", "ipl", "f1-world-championship")));
	}

	@Test
	void excludesInactiveCompetitions() throws Exception {
		jdbc.update("UPDATE competitions SET is_active = FALSE WHERE slug = 'ipl'");
		list("?sport=cricket").andExpect(jsonPath("$[*].slug").value(contains("icc-cricket-world-cup")));
	}

	@Test
	void excludesInactiveSportsWhenListingAll() throws Exception {
		jdbc.update("UPDATE sports SET is_active = FALSE WHERE slug <> 'formula1'");
		list("").andExpect(jsonPath("$[*].slug").value(contains("f1-world-championship")));
	}

	@Test
	void rejectsUnknownSport() throws Exception {
		list("?sport=curling").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value(containsString("curling")));
	}

	private ResultActions list(String query) throws Exception {
		return mvc.perform(get("/api/v1/competitions" + query)
			.header("Authorization", "Bearer " + TestJwtConfig.token("user_any")));
	}

}
