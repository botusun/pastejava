package com.voidcode.pastejava.support;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class AdminSessionStore {

	public static final Duration SESSION_DURATION = Duration.ofHours(24);

	private final Map<String, Instant> sessions = new HashMap<>();

	public synchronized String create() {
		prune();
		String token = PasteUtil.generateToken(48);
		sessions.put(token, Instant.now().plus(SESSION_DURATION));
		return token;
	}

	public synchronized boolean check(String token) {
		prune();
		Instant expiry = sessions.get(token);
		return expiry != null && Instant.now().isBefore(expiry);
	}

	public synchronized void prune() {
		Instant now = Instant.now();
		sessions.values().removeIf(expiry -> !now.isBefore(expiry));
	}

}
