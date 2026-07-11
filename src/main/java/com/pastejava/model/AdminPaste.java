package com.pastejava.model;

import com.pastejava.support.PasteUtil;

public record AdminPaste(Paste paste, long sizeBytes) {

	public String getSizeShort() {
		return PasteUtil.formatBytes(sizeBytes);
	}

}
