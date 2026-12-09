package com.example.auditlog.service;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

public final class CanonicalJson {
	private CanonicalJson() {
	}

	public static String canonicalize(Object value, ObjectMapper mapper) {
		return write(sort(mapper.valueToTree(value)), mapper);
	}

	private static JsonNode sort(JsonNode n) {
		if (n.isObject()) {
			ObjectNode o = JsonNodeFactory.instance.objectNode();
			List<String> keys = new ArrayList<>();
			n.fieldNames().forEachRemaining(keys::add);
			Collections.sort(keys);
			for (String k : keys)
				o.set(k, sort(n.get(k)));
			return o;
		}
		if (n.isArray()) {
			ArrayNode a = JsonNodeFactory.instance.arrayNode();
			n.forEach(v -> a.add(sort(v)));
			return a;
		}
		return n;
	}

	private static String write(JsonNode n, ObjectMapper m) {
		try {
			return m.writeValueAsString(n);
		} catch (Exception e) {
			throw new IllegalArgumentException("Invalid payload", e);
		}
	}
}