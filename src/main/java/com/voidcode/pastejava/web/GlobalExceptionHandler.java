package com.voidcode.pastejava.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public Object handleTooLarge(HttpServletRequest request, MaxUploadSizeExceededException ex) {
		return WebSupport.respondError(request, HttpStatus.PAYLOAD_TOO_LARGE, "paste exceeds 10 MiB");
	}

}
