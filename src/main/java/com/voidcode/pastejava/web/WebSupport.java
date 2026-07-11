package com.voidcode.pastejava.web;

import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.ModelAndView;

import com.voidcode.pastejava.support.PasteUtil;

final class WebSupport {

	private WebSupport() {
	}

	/** HTML clients get the home page with an inline error; others get plain text. */
	static Object respondError(HttpServletRequest request, HttpStatus status, String message) {
		if (PasteUtil.wantsHtml(request)) {
			ModelAndView mv = new ModelAndView("home", Map.of("error", message));
			mv.setStatus(status);
			return mv;
		}
		return plainText(status, message);
	}

	static ResponseEntity<String> plainText(HttpStatus status, String message) {
		return ResponseEntity.status(status).contentType(MediaType.TEXT_PLAIN).body(message + "\n");
	}

	static ResponseEntity<Void> seeOther(String location) {
		return ResponseEntity.status(HttpStatus.SEE_OTHER).header("Location", location).build();
	}

	static ModelAndView notFoundPage(String id) {
		Map<String, Object> model = new HashMap<>();
		if (id != null && !id.isEmpty()) {
			model.put("id", id);
		}
		ModelAndView mv = new ModelAndView("not_found", model);
		mv.setStatus(HttpStatus.NOT_FOUND);
		return mv;
	}

}
