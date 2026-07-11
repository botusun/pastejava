package com.voidcode.pastejava.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.voidcode.pastejava.model.Paste;
import com.voidcode.pastejava.model.Submission;
import com.voidcode.pastejava.store.PasteNotFoundException;
import com.voidcode.pastejava.store.PasteStore;
import com.voidcode.pastejava.support.MediaTypeDetector;
import com.voidcode.pastejava.support.PasteUtil;
import com.voidcode.pastejava.support.RateLimiter;
import com.voidcode.pastejava.support.UnlockSessionStore;

@Controller
public class PasteController {

	private static final Logger log = LoggerFactory.getLogger(PasteController.class);

	private final PasteStore store;

	private final RateLimiter rateLimiter;

	private final UnlockSessionStore unlockSessions;

	private final MediaTypeDetector detector;

	public PasteController(PasteStore store, RateLimiter rateLimiter, UnlockSessionStore unlockSessions,
			MediaTypeDetector detector) {
		this.store = store;
		this.rateLimiter = rateLimiter;
		this.unlockSessions = unlockSessions;
		this.detector = detector;
	}

	@GetMapping("/")
	public String home() {
		return "home";
	}

	@PostMapping("/")
	public Object createPaste(HttpServletRequest request) throws IOException {
		boolean html = PasteUtil.wantsHtml(request);
		String ip = PasteUtil.extractClientIp(request);
		if (!rateLimiter.isAllowed(ip)) {
			return WebSupport.respondError(request, HttpStatus.TOO_MANY_REQUESTS, "rate limit exceeded");
		}

		Submission sub;
		try {
			sub = SubmissionExtractor.extract(request, detector);
		}
		catch (SubmissionExtractor.TooLargeException ex) {
			return WebSupport.respondError(request, HttpStatus.PAYLOAD_TOO_LARGE, "paste exceeds 10 MiB");
		}
		catch (SubmissionExtractor.InvalidSubmissionException ex) {
			return WebSupport.respondError(request, HttpStatus.BAD_REQUEST, ex.getMessage());
		}

		Paste paste;
		try {
			if (sub.hasFile()) {
				String title = sub.title().isEmpty() ? sub.fileName() : sub.title();
				paste = store.saveFile(title, sub.fileName(), sub.mediaType(), sub.data(), sub.opts());
			}
			else if (sub.text() == null || sub.text().trim().isEmpty()) {
				return WebSupport.respondError(request, HttpStatus.BAD_REQUEST, "content or file is required");
			}
			else {
				paste = store.saveText(sub.title(), sub.text(), sub.opts());
			}
		}
		catch (RuntimeException ex) {
			log.error("save paste", ex);
			return WebSupport.plainText(HttpStatus.INTERNAL_SERVER_ERROR, "unable to save paste");
		}

		if (html) {
			String location = (paste.isBurn() ? "/created/" : "/p/") + paste.getId();
			return WebSupport.seeOther(location);
		}
		String location = "/" + paste.getId();
		return ResponseEntity.status(HttpStatus.CREATED)
			.header(HttpHeaders.LOCATION, location)
			.contentType(MediaType.TEXT_PLAIN)
			.body(PasteUtil.baseUrl(request) + location + "\n");
	}

	@GetMapping("/p/{id}")
	public Object pastePage(@PathVariable String id) {
		Paste paste;
		try {
			// Atomically consume unprotected text burn pastes on page view.
			paste = store.get(id, row -> row.burn() && row.mediaType().startsWith("text/")
					&& row.passwordHash().isEmpty());
		}
		catch (PasteNotFoundException ex) {
			return WebSupport.notFoundPage(id);
		}
		if (paste.isProtected()) {
			return new ModelAndView("locked", Map.of("id", paste.getId()));
		}
		return pasteView(paste);
	}

	@PostMapping("/p/{id}")
	public Object unlockPaste(@PathVariable String id, @RequestParam(name = "password", required = false) String password,
			HttpServletResponse response) {
		Paste paste;
		try {
			paste = store.get(id, row -> false);
		}
		catch (PasteNotFoundException ex) {
			return WebSupport.notFoundPage(id);
		}
		if (!paste.isProtected()) {
			return WebSupport.seeOther("/p/" + paste.getId());
		}

		if (!PasteUtil.verifyPassword(password == null ? "" : password, paste.getPasswordHash())) {
			ModelAndView mv = new ModelAndView("locked", Map.of("id", paste.getId(), "error", "Incorrect password"));
			mv.setStatus(HttpStatus.UNAUTHORIZED);
			return mv;
		}

		if (paste.isImage() || paste.isPdf()) {
			String token = unlockSessions.create(paste.getId());
			ResponseCookie cookie = ResponseCookie.from("paste_unlock", token)
				.path("/")
				.httpOnly(true)
				.sameSite("Lax")
				.maxAge(3600)
				.build();
			response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
		}
		if (paste.isBurn() && paste.isText()) {
			try {
				store.deletePaste(paste.getId());
			}
			catch (RuntimeException ex) {
				log.warn("burn delete id={}: {}", paste.getId(), ex.toString());
			}
		}
		return pasteView(paste);
	}

	@GetMapping("/created/{id}")
	public Object created(@PathVariable String id, HttpServletRequest request) {
		if (PasteUtil.pasteIdFromPath(id).isEmpty()) {
			return WebSupport.notFoundPage(null);
		}
		return new ModelAndView("created", Map.of("shareUrl", PasteUtil.baseUrl(request) + "/p/" + id));
	}

	@GetMapping("/{id:[a-zA-Z0-9]{8}}")
	public Object rawPaste(@PathVariable String id, HttpServletRequest request) {
		// Unprotected burn pastes can be consumed immediately. Protected burn pastes
		// must survive failed auth attempts, then be consumed after auth succeeds.
		Paste paste;
		try {
			paste = store.get(id, row -> row.burn() && row.passwordHash().isEmpty());
		}
		catch (PasteNotFoundException ex) {
			if (PasteUtil.wantsHtml(request)) {
				return WebSupport.notFoundPage(id);
			}
			return WebSupport.plainText(HttpStatus.NOT_FOUND, "paste not found");
		}

		if (paste.isProtected()) {
			String password = request.getHeader("X-Password");
			if (password == null || password.isEmpty()) {
				password = request.getParameter("password");
			}
			boolean passwordOk = password != null && !password.isEmpty()
					&& PasteUtil.verifyPassword(password, paste.getPasswordHash());
			boolean sessionOk = unlockSessions.check(PasteUtil.cookieValue(request, "paste_unlock"), paste.getId());
			if (!passwordOk && !sessionOk) {
				return WebSupport.plainText(HttpStatus.UNAUTHORIZED,
						"password required - use X-Password header or ?password= query param");
			}
			if (paste.isBurn()) {
				try {
					paste = store.get(id, row -> row.burn());
				}
				catch (PasteNotFoundException ex) {
					return WebSupport.plainText(HttpStatus.NOT_FOUND, "paste not found");
				}
			}
		}

		ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_TYPE, paste.getContentType())
			.header("X-Content-Type-Options", "nosniff");
		if (!paste.getFilename().isEmpty()) {
			String disposition = paste.isText() || paste.isImage() || paste.isPdf() ? "inline" : "attachment";
			String filename = paste.getFilename().replace("\"", "");
			builder.header(HttpHeaders.CONTENT_DISPOSITION, disposition + "; filename=\"" + filename + "\"");
		}
		byte[] body = paste.getData().length > 0 ? paste.getData()
				: paste.getContent().getBytes(StandardCharsets.UTF_8);
		return builder.body(body);
	}

	private ModelAndView pasteView(Paste paste) {
		return new ModelAndView("paste", Map.of("paste", paste, "rawPath", "/" + paste.getId()));
	}

}
