package com.voidcode.pastejava.model;

public record Submission(String title, String text, String fileName, String mediaType, byte[] data,
		PasteOptions opts) {

	public boolean hasFile() {
		return data != null && data.length > 0;
	}

}
