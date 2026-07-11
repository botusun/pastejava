package com.voidcode.pastejava.store;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.voidcode.pastejava.support.AdminSessionStore;
import com.voidcode.pastejava.support.RateLimiter;
import com.voidcode.pastejava.support.UnlockSessionStore;

@Component
public class Housekeeping {

	private static final Logger log = LoggerFactory.getLogger(Housekeeping.class);

	private final PasteStore store;

	private final RateLimiter rateLimiter;

	private final AdminSessionStore adminSessions;

	private final UnlockSessionStore unlockSessions;

	public Housekeeping(PasteStore store, RateLimiter rateLimiter, AdminSessionStore adminSessions,
			UnlockSessionStore unlockSessions) {
		this.store = store;
		this.rateLimiter = rateLimiter;
		this.adminSessions = adminSessions;
		this.unlockSessions = unlockSessions;
	}

	@Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT5M")
	public void run() {
		try {
			store.deleteExpired();
		}
		catch (RuntimeException ex) {
			log.warn("expired paste cleanup: {}", ex.toString());
		}
		rateLimiter.prune();
		adminSessions.prune();
		unlockSessions.prune();
	}

}
