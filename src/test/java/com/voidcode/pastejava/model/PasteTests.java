package com.voidcode.pastejava.model;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasteTests {

	@Test
	void pasteHtmlDatesUseRfc3339() {
		Paste paste = new Paste();
		paste.setCreatedAt(OffsetDateTime.of(2026, 5, 31, 12, 34, 56, 789, ZoneOffset.ofHours(9)).toInstant());
		paste.setExpiresAt(OffsetDateTime.of(2026, 6, 7, 1, 2, 3, 456, ZoneOffset.ofHours(9)).toInstant());

		assertThat(paste.getCreatedIso()).isEqualTo("2026-05-31T03:34:56Z");
		assertThat(paste.getExpiresIso()).isEqualTo("2026-06-06T16:02:03Z");
	}

}
