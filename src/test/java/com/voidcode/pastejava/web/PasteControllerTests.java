package com.voidcode.pastejava.web;

import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.voidcode.pastejava.model.Paste;
import com.voidcode.pastejava.model.PasteOptions;
import com.voidcode.pastejava.store.PasteNotFoundException;
import com.voidcode.pastejava.store.PasteStore;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PasteControllerTests {

	@TempDir
	static Path tempDir;

	@DynamicPropertySource
	static void storeProperties(DynamicPropertyRegistry registry) {
		registry.add("app.data-dir", () -> tempDir.toString());
	}

	@Autowired
	MockMvc mvc;

	@Autowired
	PasteStore store;

	@Test
	void protectedBurnRawAccessRequiresAuthBeforeDelete() throws Exception {
		Paste paste = store.saveText("secret", "hello",
				new PasteOptions(Duration.ofHours(1), true, "", "pass"));

		mvc.perform(get("/" + paste.getId())).andExpect(status().isUnauthorized());
		assertThatCode(() -> store.get(paste.getId(), row -> false))
			.as("paste must survive a failed auth attempt")
			.doesNotThrowAnyException();

		mvc.perform(get("/" + paste.getId()).header("X-Password", "pass"))
			.andExpect(status().isOk())
			.andExpect(content().string("hello\n"));
		assertThatExceptionOfType(PasteNotFoundException.class)
			.as("paste must be consumed after an authenticated burn read")
			.isThrownBy(() -> store.get(paste.getId(), row -> false));
	}

	@Test
	void healthEndpointReturnsOk() throws Exception {
		mvc.perform(get("/healthz"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith("application/json"))
			.andExpect(jsonPath("$.status").value("ok"));
	}

	@Test
	void homePageExposesTitleAndE2eControls() throws Exception {
		mvc.perform(get("/").header("Accept", "text/html"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("name=\"title\"")))
			.andExpect(content().string(containsString("id=\"e2e-checkbox\"")))
			.andExpect(content().string(containsString("/static/e2e.js")));
	}

	@Test
	void pastePageShowsSubmittedTitleAndCodeControls() throws Exception {
		String location = mvc.perform(post("/")
				.header("Accept", "text/html")
				.contentType("application/x-www-form-urlencoded")
				.param("title", "Release Notes")
				.param("content", "line 1\nline 2"))
			.andExpect(status().isSeeOther())
			.andReturn()
			.getResponse()
			.getHeader("Location");

		mvc.perform(get(location).header("Accept", "text/html"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Release Notes")))
			.andExpect(content().string(containsString("id=\"wrap-toggle\"")))
			.andExpect(content().string(containsString("id=\"e2e-notice\"")));
	}

}
