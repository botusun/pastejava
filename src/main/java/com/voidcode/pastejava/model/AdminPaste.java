package com.voidcode.pastejava.model;

import com.voidcode.pastejava.support.PasteUtil;

public record AdminPaste(Paste paste, long sizeBytes) {

	public String getSizeShort() {
		return PasteUtil.formatBytes(sizeBytes);
	}

}
