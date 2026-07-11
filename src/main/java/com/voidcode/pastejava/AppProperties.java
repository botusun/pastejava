package com.voidcode.pastejava;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String dataDir, String adminSecret) {

	public AppProperties {
		if (dataDir == null || dataDir.isBlank()) {
			dataDir = "data";
		}
		adminSecret = adminSecret == null ? "" : adminSecret.trim();
	}

}
