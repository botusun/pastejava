package com.voidcode.pastejava.model;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class Paste {

	private String id = "";
	private String title = "";
	private String content = "";
	private byte[] data = new byte[0];
	private String mediaType = "";
	private String filename = "";
	private String language = "";
	private String passwordHash = "";
	private Instant createdAt = Instant.EPOCH;
	private Instant expiresAt = Instant.EPOCH;
	private boolean burn;

	public String getContentType() {
		if (mediaType == null || mediaType.isBlank()) {
			return "text/plain; charset=utf-8";
		}
		return mediaType;
	}

	public boolean isImage() {
		return getContentType().startsWith("image/");
	}

	public boolean isPdf() {
		return getContentType().equals("application/pdf");
	}

	public boolean isText() {
		return getContentType().startsWith("text/");
	}

	public boolean isProtected() {
		return passwordHash != null && !passwordHash.isEmpty();
	}

	public String getShortType() {
		String ct = getContentType();
		int idx = ct.indexOf(';');
		return idx >= 0 ? ct.substring(0, idx).trim() : ct;
	}

	public int getSize() {
		return data.length == 0 ? content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length : data.length;
	}

	public String getCreatedIso() {
		return createdAt.truncatedTo(ChronoUnit.SECONDS).toString();
	}

	public String getExpiresIso() {
		return expiresAt.truncatedTo(ChronoUnit.SECONDS).toString();
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public byte[] getData() {
		return data;
	}

	public void setData(byte[] data) {
		this.data = data;
	}

	public String getMediaType() {
		return mediaType;
	}

	public void setMediaType(String mediaType) {
		this.mediaType = mediaType;
	}

	public String getFilename() {
		return filename;
	}

	public void setFilename(String filename) {
		this.filename = filename;
	}

	public String getLanguage() {
		return language;
	}

	public void setLanguage(String language) {
		this.language = language;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Instant expiresAt) {
		this.expiresAt = expiresAt;
	}

	public boolean isBurn() {
		return burn;
	}

	public void setBurn(boolean burn) {
		this.burn = burn;
	}

}
