package com.voidcode.pastejava.model;

import com.voidcode.pastejava.support.PasteUtil;

public class AdminStats {

	private int total;
	private int text;
	private int files;
	private int protectedCount;
	private int burn;
	private int expiring24h;
	private long totalBytes;

	public void tally(Paste paste, long sizeBytes, boolean expiringWithin24h) {
		total++;
		totalBytes += sizeBytes;
		if (paste.isText()) {
			text++;
		}
		else {
			files++;
		}
		if (paste.isProtected()) {
			protectedCount++;
		}
		if (paste.isBurn()) {
			burn++;
		}
		if (expiringWithin24h) {
			expiring24h++;
		}
	}

	public String getTotalSize() {
		return PasteUtil.formatBytes(totalBytes);
	}

	public int getTotal() {
		return total;
	}

	public int getText() {
		return text;
	}

	public int getFiles() {
		return files;
	}

	public int getProtected() {
		return protectedCount;
	}

	public int getBurn() {
		return burn;
	}

	public int getExpiring24h() {
		return expiring24h;
	}

	public long getTotalBytes() {
		return totalBytes;
	}

}
