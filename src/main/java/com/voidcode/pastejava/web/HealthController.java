package com.voidcode.pastejava.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.voidcode.pastejava.store.PasteStore;

@RestController
public class HealthController {

	private final PasteStore store;

	public HealthController(PasteStore store) {
		this.store = store;
	}

	@GetMapping(value = "/healthz", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Map<String, String>> health() {
		if (store.isHealthy()) {
			return ResponseEntity.ok(Map.of("status", "ok"));
		}
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("status", "error"));
	}

}
