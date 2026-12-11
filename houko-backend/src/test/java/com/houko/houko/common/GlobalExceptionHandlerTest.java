package com.houko.houko.common;

import com.houko.houko.support.IntegrationTest;
import com.houko.houko.support.TestJwtConfig;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@Import(GlobalExceptionHandlerTest.FailingController.class)
class GlobalExceptionHandlerTest {

	@Autowired
	MockMvc mvc;

	@Test
	void unexpectedErrorBecomesGeneric500WithoutInternals() throws Exception {
		mvc.perform(get("/test/boom").header("Authorization", "Bearer " + TestJwtConfig.token("user_x")))
			.andExpect(status().isInternalServerError())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("An unexpected error occurred"))
			.andExpect(content().string(not(containsString("secret-internal-detail"))));
	}

	@Test
	void springMvcErrorsKeepTheirStatus() throws Exception {
		mvc.perform(get("/test/number?n=abc").header("Authorization", "Bearer " + TestJwtConfig.token("user_x")))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@RestController
	static class FailingController {

		@GetMapping("/test/boom")
		String boom() {
			throw new IllegalStateException("secret-internal-detail");
		}

		@GetMapping("/test/number")
		int number(@RequestParam int n) {
			return n;
		}

	}

}
