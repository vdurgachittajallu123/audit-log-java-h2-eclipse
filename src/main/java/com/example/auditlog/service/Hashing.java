package com.example.auditlog.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;

public final class Hashing {
	private Hashing() {
	}

	public static String sha256(String s) {
		try {
			return HexFormat.of()
					.formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String p(String s) {
		return s.length() + ":" + s;
	}

	public static String hashRecord(String prev, long seq, String id, String type, String actor, String rt, String rid,
			String payload, String time) {
		return sha256(
				p(prev) + p(Long.toString(seq)) + p(id) + p(type) + p(actor) + p(rt) + p(rid) + p(payload) + p(time));
	}
}