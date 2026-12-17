package com.portfolio.utils.selfhealing;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Configuracion del self-healing. Se carga de {@code selfhealing.properties} (classpath)
 * y puede sobrescribirse con propiedades de sistema ({@code -Dselfhealing.enabled=false})
 * o con las variables de entorno {@code SELF_HEALING} y {@code SELF_HEALING_TIMEOUT_SECONDS}.
 */
public class SelfHealingConfig {

	private final Properties props = new Properties();

	public SelfHealingConfig() {
		this(new Properties());
	}

	public SelfHealingConfig(Properties overrides) {
		try (InputStream in = SelfHealingConfig.class.getClassLoader().getResourceAsStream("selfhealing.properties")) {
			if (in != null) {
				props.load(in);
			}
		} catch (IOException e) {
			System.err.println("[self-healing] No se pudo leer selfhealing.properties: " + e.getMessage());
		}
		for (String key : System.getProperties().stringPropertyNames()) {
			if (key.startsWith("selfhealing.")) {
				props.setProperty(key, System.getProperty(key));
			}
		}
		String env = System.getenv("SELF_HEALING");
		if (env != null) {
			props.setProperty("selfhealing.enabled", String.valueOf(!env.trim().matches("(?i)0|false|off|no")));
		}
		String envTimeout = System.getenv("SELF_HEALING_TIMEOUT_SECONDS");
		if (envTimeout != null) {
			props.setProperty("selfhealing.primaryTimeoutSeconds", envTimeout.trim());
		}
		props.putAll(overrides);
	}

	public static SelfHealingConfig load() {
		return new SelfHealingConfig();
	}

	public SelfHealingConfig with(String key, Object value) {
		props.setProperty(key, String.valueOf(value));
		return this;
	}

	private String get(String key, String def) {
		return props.getProperty(key, def).trim();
	}

	private double getDouble(String key, double def) {
		return Double.parseDouble(get(key, String.valueOf(def)));
	}

	public boolean isEnabled() {
		return Boolean.parseBoolean(get("selfhealing.enabled", "true"));
	}

	/** Segundos que se espera al localizador original antes de intentar repararlo. */
	public long getPrimaryTimeoutSeconds() {
		return Long.parseLong(get("selfhealing.primaryTimeoutSeconds", "10"));
	}

	public double getMinConfidence() {
		return getDouble("selfhealing.minConfidence", 0.6);
	}

	public double getHighConfidence() {
		return getDouble("selfhealing.highConfidence", 0.9);
	}

	public double getSimilarityThreshold() {
		return getDouble("selfhealing.similarityThreshold", 0.65);
	}

	public double getAmbiguityMargin() {
		return getDouble("selfhealing.ambiguityMargin", 0.05);
	}

	public int getScanLimit() {
		return Integer.parseInt(get("selfhealing.scanLimit", "5000"));
	}

	public boolean isPersist() {
		return Boolean.parseBoolean(get("selfhealing.persist", "true"));
	}

	public Path getDirectory() {
		return Paths.get(get("selfhealing.directory", ".self-healing"));
	}

	public Path getReportFile() {
		return Paths.get(get("selfhealing.report", "reports/self-healing.json"));
	}

	public boolean isRuleEnabled(String ruleName) {
		return Boolean.parseBoolean(get("selfhealing.rule." + ruleName, "true"));
	}
}
