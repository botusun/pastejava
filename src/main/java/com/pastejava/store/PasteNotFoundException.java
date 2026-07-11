package com.pastejava.store;

public class PasteNotFoundException extends RuntimeException {

	public PasteNotFoundException() {
		super("paste not found");
	}

}
