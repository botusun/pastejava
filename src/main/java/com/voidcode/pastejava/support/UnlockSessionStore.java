package com.voidcode.pastejava.support;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class UnlockSessionStore {

	public static final Duration SESSION_DURATION = Duration.ofHours(1);

	private record UnlockEntry(String pasteId, Instant expiresAt) {
	}

	private final Map<String, UnlockEntry> sessions = new HashMap<>();

	public synchronized String create(String pasteId) {
		prune();
		String token = PasteUtil.generateToken(48);
		sessions.put(token, new UnlockEntry(pasteId, Instant.now().plus(SESSION_DURATION)));
		return token;
	}

	public synchronized boolean check(String token, String pasteId) {
		UnlockEntry entry = sessions.get(token);
		return entry != null && entry.pasteId().equals(pasteId) && Instant.now().isBefore(entry.expiresAt());
	}

	public synchronized void prune() {
		Instant now = Instant.now();
		sessions.values().removeIf(entry -> !now.isBefore(entry.expiresAt()));
	}

}
