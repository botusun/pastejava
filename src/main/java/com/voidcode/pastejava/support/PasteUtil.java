package com.voidcode.pastejava.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class PasteUtil {

	public static final int MAX_PASTE_BYTES = 10 << 20;

	public static final int ID_LENGTH = 8;

	private static final Duration DEFAULT_TTL = Duration.ofDays(7);

	private static final String ID_ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

	private static final SecureRandom RANDOM = new SecureRandom();

	private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

	private PasteUtil() {
	}

	public static Duration parseTtl(String value) {
		return switch (value == null ? "" : value.trim()) {
			case "1h" -> Duration.ofHours(1);
			case "1d" -> Duration.ofDays(1);
			case "30d" -> Duration.ofDays(30);
			default -> DEFAULT_TTL;
		};
	}

	public static String hashPassword(String password) {
		if (password == null || password.isEmpty()) {
			return "";
		}
		return BCRYPT.encode(password);
	}

	public static boolean verifyPassword(String password, String hash) {
		if (password == null || hash == null || hash.isEmpty()) {
			return false;
		}
		try {
			return BCRYPT.matches(password, hash);
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

	public static boolean constantTimeEquals(String a, String b) {
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}

	public static String sanitizeTitle(String title) {
		String trimmed = title == null ? "" : title.trim();
		return trimmed.isEmpty() ? "Untitled" : trimmed;
	}

	public static String normalizeContent(String content) {
		String normalized = content.replace("\r\n", "\n");
		int end = normalized.length();
		while (end > 0 && normalized.charAt(end - 1) == '\n') {
			end--;
		}
		return normalized.substring(0, end) + "\n";
	}

	public static String generateId() {
		return generateToken(ID_LENGTH);
	}

	public static String generateToken(int length) {
		StringBuilder sb = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			sb.append(ID_ALPHABET.charAt(RANDOM.nextInt(ID_ALPHABET.length())));
		}
		return sb.toString();
	}

	public static String contentRelPath(String id) {
		return "files/" + id;
	}

	public static Optional<String> pasteIdFromPath(String path) {
		String id = path == null ? "" : path.trim();
		if (id.length() != ID_LENGTH) {
			return Optional.empty();
		}
		for (int i = 0; i < id.length(); i++) {
			char c = id.charAt(i);
			if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9'))) {
				return Optional.empty();
			}
		}
		return Optional.of(id);
	}

	public static boolean wantsHtml(HttpServletRequest request) {
		String accept = header(request, "Accept");
		String contentType = header(request, "Content-Type");
		return accept.contains("text/html") || contentType.startsWith("application/x-www-form-urlencoded");
	}

	public static String baseUrl(HttpServletRequest request) {
		String scheme = header(request, "X-Forwarded-Proto");
		if (scheme.isEmpty()) {
			scheme = "http";
		}
		String host = header(request, "Host");
		if (host.isEmpty()) {
			host = "localhost:8080";
		}
		return scheme + "://" + host;
	}

	public static String cookieValue(HttpServletRequest request, String name) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return "";
		}
		for (Cookie cookie : cookies) {
			if (cookie.getName().equals(name)) {
				return cookie.getValue();
			}
		}
		return "";
	}

	public static String extractClientIp(HttpServletRequest request) {
		String xff = header(request, "X-Forwarded-For");
		if (!xff.isEmpty()) {
			return xff.split(",", 2)[0].trim();
		}
		String xri = header(request, "X-Real-IP");
		if (!xri.isEmpty()) {
			return xri.trim();
		}
		return request.getRemoteAddr();
	}

	public static String formatBytes(long bytes) {
		String[] units = { "B", "KiB", "MiB", "GiB", "TiB" };
		double size = bytes;
		int unit = 0;
		while (size >= 1024 && unit < units.length - 1) {
			size /= 1024;
			unit++;
		}
		if (unit == 0) {
			return bytes + " " + units[unit];
		}
		if (size < 10) {
			return String.format(Locale.ROOT, "%.1f %s", size, units[unit]);
		}
		return String.format(Locale.ROOT, "%.0f %s", size, units[unit]);
	}

	public static String languageFromFilename(String filename) {
		String name = filename == null ? "" : filename;
		int dot = name.lastIndexOf('.');
		String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
		return switch (ext) {
			case "go" -> "go";
			case "js", "mjs" -> "javascript";
			case "ts" -> "typescript";
			case "py" -> "python";
			case "rb" -> "ruby";
			case "rs" -> "rust";
			case "java" -> "java";
			case "c" -> "c";
			case "cpp", "cc", "cxx" -> "cpp";
			case "cs" -> "csharp";
			case "php" -> "php";
			case "sh", "bash" -> "bash";
			case "yaml", "yml" -> "yaml";
			case "json" -> "json";
			case "xml" -> "xml";
			case "html", "htm" -> "html";
			case "css" -> "css";
			case "sql" -> "sql";
			case "md", "markdown" -> "markdown";
			case "kt" -> "kotlin";
			case "swift" -> "swift";
			case "diff", "patch" -> "diff";
			default -> "";
		};
	}

	private static String header(HttpServletRequest request, String name) {
		String value = request.getHeader(name);
		return value == null ? "" : value;
	}

}
