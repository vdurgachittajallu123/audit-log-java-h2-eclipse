package com.example.auditlog.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HashingTest {
	@Test
	void sha256IsStable() {
		String h = Hashing.sha256("audit");
		assertEquals(64, h.length());
		assertEquals(h, Hashing.sha256("audit"));
	}

	@Test
	void fieldBoundariesMatter() {
		assertNotEquals(Hashing.hashRecord("p", 1, "id", "ab", "c", "d", "e", "{}", "t"),
				Hashing.hashRecord("p", 1, "id", "a", "bc", "d", "e", "{}", "t"));
	}
}