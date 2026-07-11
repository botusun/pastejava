package com.voidcode.pastejava.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;

import com.voidcode.pastejava.model.PasteOptions;
import com.voidcode.pastejava.model.Submission;
import com.voidcode.pastejava.support.MediaTypeDetector;
import com.voidcode.pastejava.support.PasteUtil;

/**
 * Builds a {@link Submission} from the three accepted request shapes:
 * form-urlencoded (browser text form), multipart (file upload), and a raw body
 * (curl-style) with options in query params or X-* headers.
 */
public final class SubmissionExtractor {

	public static class TooLargeException extends RuntimeException {
	}

	public static class InvalidSubmissionException extends RuntimeException {

		public InvalidSubmissionException(String message) {
			super(message);
		}

	}

	private SubmissionExtractor() {
	}

	public static Submission extract(HttpServletRequest request, MediaTypeDetector detector) throws IOException {
		String contentType = request.getContentType() == null ? "" : request.getContentType();

		if (contentType.startsWith("application/x-www-form-urlencoded")) {
			if (request.getContentLengthLong() > PasteUtil.MAX_PASTE_BYTES) {
				throw new TooLargeException();
			}
			return new Submission(param(request, "title"), param(request, "content"), "", "", null,
					optionsFromParams(request));
		}

		if (contentType.startsWith("multipart/form-data")) {
			return extractMultipart(request, detector);
		}

		return extractRaw(request);
	}

	private static Submission extractMultipart(HttpServletRequest request, MediaTypeDetector detector)
			throws IOException {
		String uploadName = "";
		byte[] uploadData = null;
		try {
			for (Part part : request.getParts()) {
				if ("file".equals(part.getName()) && part.getSubmittedFileName() != null) {
					uploadName = part.getSubmittedFileName();
					try (InputStream in = part.getInputStream()) {
						uploadData = in.readAllBytes();
					}
				}
			}
		}
		catch (ServletException | IllegalStateException ex) {
			throw new InvalidSubmissionException("invalid file upload");
		}

		PasteOptions opts = optionsFromParams(request);
		if (uploadData != null && uploadData.length > 0) {
			if (uploadData.length > PasteUtil.MAX_PASTE_BYTES) {
				throw new TooLargeException();
			}
			if (opts.language().isEmpty()) {
				opts = new PasteOptions(opts.ttl(), opts.burn(), PasteUtil.languageFromFilename(uploadName),
						opts.password());
			}
			return new Submission(param(request, "title"), "", uploadName, detector.detect(uploadName, uploadData),
					uploadData, opts);
		}
		return new Submission(param(request, "title"), param(request, "content"), "", "", null, opts);
	}

	private static Submission extractRaw(HttpServletRequest request) throws IOException {
		byte[] body;
		try (InputStream in = request.getInputStream()) {
			body = in.readNBytes(PasteUtil.MAX_PASTE_BYTES + 1);
		}
		if (body.length > PasteUtil.MAX_PASTE_BYTES) {
			throw new TooLargeException();
		}

		String ttl = headerOrQuery(request, "X-TTL", "ttl");
		String burn = headerOrQuery(request, "X-Burn", "burn");
		String language = headerOrQuery(request, "X-Language", "language");
		String password = headerOrQuery(request, "X-Paste-Password", "paste-password");

		return new Submission(queryParam(request, "title"), new String(body, StandardCharsets.UTF_8), "", "", null,
				new PasteOptions(PasteUtil.parseTtl(ttl), "1".equals(burn), language, password));
	}

	private static PasteOptions optionsFromParams(HttpServletRequest request) {
		return new PasteOptions(PasteUtil.parseTtl(param(request, "ttl")), "1".equals(param(request, "burn")),
				param(request, "language"), param(request, "password"));
	}

	private static String param(HttpServletRequest request, String name) {
		String value = request.getParameter(name);
		return value == null ? "" : value;
	}

	private static String queryParam(HttpServletRequest request, String name) {
		// Avoids getParameter so the raw body is never consumed as form data.
		String query = request.getQueryString();
		if (query == null) {
			return "";
		}
		for (String pair : query.split("&")) {
			int eq = pair.indexOf('=');
			String key = eq >= 0 ? pair.substring(0, eq) : pair;
			if (java.net.URLDecoder.decode(key, StandardCharsets.UTF_8).equals(name)) {
				return eq >= 0 ? java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8) : "";
			}
		}
		return "";
	}

	private static String headerOrQuery(HttpServletRequest request, String headerName, String queryName) {
		String value = request.getHeader(headerName);
		if (value == null || value.isEmpty()) {
			value = queryParam(request, queryName);
		}
		return value == null ? "" : value;
	}

}
