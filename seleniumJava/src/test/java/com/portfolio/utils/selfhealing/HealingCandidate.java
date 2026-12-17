package com.portfolio.utils.selfhealing;

import org.openqa.selenium.By;

/** Localizador propuesto por una regla, con su confianza base. */
public class HealingCandidate {

	private final By locator;
	private final String rule;
	private final double confidence;
	private final Double directScore;

	public HealingCandidate(By locator, String rule, double confidence) {
		this(locator, rule, confidence, null);
	}

	/** @param directScore puntaje ya calculado por la regla (no se vuelve a comparar con la huella). */
	public HealingCandidate(By locator, String rule, double confidence, Double directScore) {
		this.locator = locator;
		this.rule = rule;
		this.confidence = confidence;
		this.directScore = directScore;
	}

	public By getLocator() {
		return locator;
	}

	public String getRule() {
		return rule;
	}

	public double getConfidence() {
		return confidence;
	}

	public Double getDirectScore() {
		return directScore;
	}
}
