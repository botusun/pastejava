package com.voidcode.pastejava.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.voidcode.pastejava.support.PasteUtil;

/**
 * Fallback for unmatched routes: HTML clients get the styled not-found page,
 * mirroring pastego's router NotFound handler.
 */
@Controller
public class AppErrorController implements ErrorController {

	@RequestMapping("/error")
	public Object handleError(HttpServletRequest request) {
		Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		int status = code instanceof Integer i ? i : 500;
		if (status == 404) {
			if (PasteUtil.wantsHtml(request)) {
				return WebSupport.notFoundPage(null);
			}
			return WebSupport.plainText(HttpStatus.NOT_FOUND, "paste not found");
		}
		HttpStatus resolved = HttpStatus.resolve(status);
		if (resolved == null) {
			resolved = HttpStatus.INTERNAL_SERVER_ERROR;
		}
		return WebSupport.plainText(resolved, resolved.getReasonPhrase().toLowerCase());
	}

}
