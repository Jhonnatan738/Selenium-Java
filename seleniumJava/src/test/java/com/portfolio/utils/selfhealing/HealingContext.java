package com.portfolio.utils.selfhealing;

import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Informacion disponible para que las reglas propongan candidatos. */
public class HealingContext {

	private final WebDriver driver;
	private final By original;
	private final LocatorIntent intent;
	private final Map<String, String> fingerprint;
	private final Map<String, Object> cachedRepair;
	private final boolean multiple;
	private final SelfHealingConfig config;

	public HealingContext(WebDriver driver, By original, Map<String, String> fingerprint,
			Map<String, Object> cachedRepair, boolean multiple, SelfHealingConfig config) {
		this.driver = driver;
		this.original = original;
		this.intent = LocatorIntent.of(original);
		this.fingerprint = fingerprint;
		this.cachedRepair = cachedRepair;
		this.multiple = multiple;
		this.config = config;
	}

	public WebDriver getDriver() {
		return driver;
	}

	public By getOriginal() {
		return original;
	}

	public LocatorIntent getIntent() {
		return intent;
	}

	/** Huella registrada en el ultimo exito del localizador (puede estar vacia). */
	public Map<String, String> getFingerprint() {
		return fingerprint;
	}

	public Map<String, Object> getCachedRepair() {
		return cachedRepair;
	}

	public boolean isMultiple() {
		return multiple;
	}

	public SelfHealingConfig getConfig() {
		return config;
	}
}
