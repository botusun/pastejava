package com.voidcode.pastejava.store;

import java.time.Instant;

import com.voidcode.pastejava.model.Paste;

/**
 * Raw metadata row. Timestamps are nanoseconds since epoch, matching the
 * original pastego SQLite schema so existing databases keep working.
 */
public record PasteRow(String id, String title, String mediaType, String filename, String contentPath,
		long createdAtNanos, long expiresAtNanos, boolean burn, String language, String passwordHash) {

	public Paste toPaste() {
		Paste paste = new Paste();
		paste.setId(id);
		paste.setTitle(title);
		paste.setMediaType(mediaType);
		paste.setFilename(filename);
		paste.setLanguage(language);
		paste.setPasswordHash(passwordHash);
		paste.setCreatedAt(fromNanos(createdAtNanos));
		paste.setExpiresAt(fromNanos(expiresAtNanos));
		paste.setBurn(burn);
		return paste;
	}

	public static long toNanos(Instant instant) {
		return Math.addExact(Math.multiplyExact(instant.getEpochSecond(), 1_000_000_000L), instant.getNano());
	}

	public static Instant fromNanos(long nanos) {
		return Instant.ofEpochSecond(Math.floorDiv(nanos, 1_000_000_000L), Math.floorMod(nanos, 1_000_000_000L));
	}

}
