package com.voidcode.pastejava.model;

import java.time.Duration;

public record PasteOptions(Duration ttl, boolean burn, String language, String password) {

	public PasteOptions {
		if (language == null) {
			language = "";
		}
		if (password == null) {
			password = "";
		}
	}

}
