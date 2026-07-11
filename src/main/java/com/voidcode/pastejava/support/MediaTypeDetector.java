package com.voidcode.pastejava.support;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

@Component
public class MediaTypeDetector {

	private static final String OCTET_STREAM = "application/octet-stream";

	private final Tika tika = new Tika();

	public String detect(String filename, byte[] data) {
		String detected = tika.detect(data);
		if (OCTET_STREAM.equals(detected)) {
			if (isValidUtf8(data)) {
				return "text/plain; charset=utf-8";
			}
			if (filename != null && !filename.isBlank()) {
				String byName = tika.detect(filename);
				if (!OCTET_STREAM.equals(byName)) {
					return byName;
				}
			}
			return OCTET_STREAM;
		}
		if ("text/plain".equals(detected)) {
			return "text/plain; charset=utf-8";
		}
		return detected;
	}

	private static boolean isValidUtf8(byte[] data) {
		try {
			StandardCharsets.UTF_8.newDecoder()
				.onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT)
				.decode(ByteBuffer.wrap(data));
			return true;
		}
		catch (CharacterCodingException ex) {
			return false;
		}
	}

}
