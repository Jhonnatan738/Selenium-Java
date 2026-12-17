package com.portfolio.utils.selfhealing;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registro de un localizador reparado. */
public class HealingEvent {

	private final String originalLocator;
	private final String healedLocator;
	private final String rule;
	private final double confidence;
	private final boolean multiple;
	private final String url;
	private final String date = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();

	public HealingEvent(String originalLocator, String healedLocator, String rule, double confidence,
			boolean multiple, String url) {
		this.originalLocator = originalLocator;
		this.healedLocator = healedLocator;
		this.rule = rule;
		this.confidence = Math.round(confidence * 1000) / 1000.0;
		this.multiple = multiple;
		this.url = url;
	}

	public String getOriginalLocator() {
		return originalLocator;
	}

	public String getHealedLocator() {
		return healedLocator;
	}

	public String getRule() {
		return rule;
	}

	public double getConfidence() {
		return confidence;
	}

	public String describe() {
		return String.format("Self-healing (%s, confianza %.0f%%): '%s' -> '%s'", rule, confidence * 100,
				originalLocator, healedLocator);
	}

	public String suggestion() {
		return String.format("Actualizar '%s' por '%s' (regla %s, confianza %.0f%%)", originalLocator, healedLocator,
				rule, confidence * 100);
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("selector_original", originalLocator);
		m.put("selector_reparado", healedLocator);
		m.put("regla", rule);
		m.put("confianza", confidence);
		m.put("multiple", multiple);
		m.put("url", url);
		m.put("fecha", date);
		return m;
	}
}
