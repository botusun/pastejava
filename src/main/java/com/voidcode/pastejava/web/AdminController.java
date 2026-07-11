package com.voidcode.pastejava.web;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;

import com.voidcode.pastejava.AppProperties;
import com.voidcode.pastejava.model.AdminDashboard;
import com.voidcode.pastejava.store.PasteStore;
import com.voidcode.pastejava.support.AdminSessionStore;
import com.voidcode.pastejava.support.PasteUtil;

@Controller
public class AdminController {

	private static final String ADMIN_SESSION_COOKIE = "admin_session";

	private static final Logger log = LoggerFactory.getLogger(AdminController.class);

	private final PasteStore store;

	private final AdminSessionStore adminSessions;

	private final AppProperties props;

	public AdminController(PasteStore store, AdminSessionStore adminSessions, AppProperties props) {
		this.store = store;
		this.adminSessions = adminSessions;
		this.props = props;
	}

	@GetMapping("/admin")
	public Object admin(HttpServletRequest request) {
		String secret = props.adminSecret();
		if (secret.isEmpty()) {
			return WebSupport.plainText(HttpStatus.NOT_FOUND, "404 page not found");
		}
		if (!isAuthenticated(request, secret)) {
			if (PasteUtil.wantsHtml(request)) {
				return "admin_login";
			}
			return WebSupport.plainText(HttpStatus.UNAUTHORIZED, "unauthorized");
		}
		return dashboardView();
	}

	@PostMapping("/admin")
	public Object adminAction(HttpServletRequest request, HttpServletResponse response) {
		String secret = props.adminSecret();
		if (secret.isEmpty()) {
			return WebSupport.plainText(HttpStatus.NOT_FOUND, "404 page not found");
		}

		String action = param(request, "action");
		if ("login".equals(action)) {
			if (PasteUtil.constantTimeEquals(param(request, "secret"), secret)) {
				String session = adminSessions.create();
				ResponseCookie cookie = ResponseCookie.from(ADMIN_SESSION_COOKIE, session)
					.path("/admin")
					.httpOnly(true)
					.sameSite("Lax")
					.maxAge(AdminSessionStore.SESSION_DURATION)
					.build();
				response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
				return WebSupport.seeOther("/admin");
			}
			ModelAndView mv = new ModelAndView("admin_login", Map.of("error", "Incorrect admin secret"));
			mv.setStatus(HttpStatus.UNAUTHORIZED);
			return mv;
		}

		if (!isAuthenticated(request, secret)) {
			return WebSupport.plainText(HttpStatus.UNAUTHORIZED, "unauthorized");
		}

		var pasteId = PasteUtil.pasteIdFromPath(param(request, "id"));
		if ("delete".equals(action) && pasteId.isPresent()) {
			try {
				store.deletePaste(pasteId.get());
			}
			catch (RuntimeException ex) {
				log.error("admin delete id={}", pasteId.get(), ex);
				return WebSupport.plainText(HttpStatus.INTERNAL_SERVER_ERROR, "unable to delete paste");
			}
			return WebSupport.seeOther("/admin");
		}
		return WebSupport.plainText(HttpStatus.BAD_REQUEST, "invalid admin action");
	}

	private Object dashboardView() {
		AdminDashboard dashboard;
		try {
			dashboard = store.adminDashboard(200);
		}
		catch (RuntimeException ex) {
			log.error("admin list", ex);
			return WebSupport.plainText(HttpStatus.INTERNAL_SERVER_ERROR, "unable to load pastes");
		}
		return new ModelAndView("admin", Map.of("dashboard", dashboard));
	}

	private boolean isAuthenticated(HttpServletRequest request, String secret) {
		String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (auth != null && auth.startsWith("Bearer ")
				&& PasteUtil.constantTimeEquals(auth.substring("Bearer ".length()), secret)) {
			return true;
		}
		String token = PasteUtil.cookieValue(request, ADMIN_SESSION_COOKIE);
		return !token.isEmpty() && adminSessions.check(token);
	}

	private static String param(HttpServletRequest request, String name) {
		String value = request.getParameter(name);
		return value == null ? "" : value;
	}

}
