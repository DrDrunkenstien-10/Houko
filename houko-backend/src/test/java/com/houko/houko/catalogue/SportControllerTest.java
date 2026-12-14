package com.houko.houko.catalogue;

import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class SportControllerTest {

	@Autowired
	MockMvc mvc;

	@Test
	void rejectsMissingToken() throws Exception {
		mvc.perform(get("/api/v1/sports")).andExpect(status().isUnauthorized());
	}

	@Test
	void listsSeededSportsByName() throws Exception {
		mvc.perform(get("/api/v1/sports").header("Authorization", "Bearer " + TestJwtConfig.token("user_any")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].slug").value(contains("chess", "cricket", "football", "formula1")))
			.andExpect(jsonPath("$[*].name").value(contains("Chess", "Cricket", "Football", "Formula 1")))
			.andExpect(jsonPath("$[0].id").exists());
	}

}
