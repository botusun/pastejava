package com.voidcode.pastejava.support;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class RateLimiter {

	private final Map<String, Deque<Instant>> windows = new HashMap<>();

	private final int limit;

	private final Duration window;

	public RateLimiter() {
		this(60, Duration.ofMinutes(1));
	}

	public RateLimiter(int limit, Duration window) {
		this.limit = limit;
		this.window = window;
	}

	public synchronized boolean isAllowed(String ip) {
		Instant now = Instant.now();
		Instant cutoff = now.minus(window);
		Deque<Instant> hits = windows.computeIfAbsent(ip, k -> new ArrayDeque<>());
		while (!hits.isEmpty() && !hits.peekFirst().isAfter(cutoff)) {
			hits.pollFirst();
		}
		if (hits.size() >= limit) {
			return false;
		}
		hits.addLast(now);
		return true;
	}

	public synchronized void prune() {
		Instant cutoff = Instant.now().minus(window);
		Iterator<Map.Entry<String, Deque<Instant>>> it = windows.entrySet().iterator();
		while (it.hasNext()) {
			Deque<Instant> hits = it.next().getValue();
			while (!hits.isEmpty() && !hits.peekFirst().isAfter(cutoff)) {
				hits.pollFirst();
			}
			if (hits.isEmpty()) {
				it.remove();
			}
		}
	}

}
