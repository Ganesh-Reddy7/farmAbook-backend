package com.farmabook.farmAbook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"mandi.feed.api-key=", "app.oldest-version=1.4.0", "news.feed.enabled=false"})
@AutoConfigureMockMvc
class FarmAbookApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	void theAppAsksForTheOldestVersionWithoutALogin() throws Exception {
		mockMvc.perform(get("/api/app/version"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.response.oldestVersion").value("1.4.0"));
	}

}
