package com.portfolio.utils.selfhealing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Motor de self-healing basado en reglas para localizadores de Selenium.
 *
 * <ol>
 * <li>Espera al localizador original durante {@code primaryTimeoutSeconds}. Si existe, guarda
 * la huella del elemento como linea base y lo devuelve sin cambios.</li>
 * <li>Si no existe, aplica las reglas en orden de prioridad, valida cada candidato en la pagina
 * (unico, o al menos uno para listas), lo puntua contra la huella y elige el mejor.</li>
 * <li>Si ninguna reparacion supera {@code minConfidence} devuelve el localizador original: la
 * espera normal continua y la prueba falla igual que sin self-healing.</li>
 * </ol>
 */
public class SelfHealingEngine {

	private static SelfHealingEngine instance;

	private final SelfHealingConfig config;
	private final HealingStore store;
	private final List<HealingRule> rules;
	private final List<HealingEvent> events = new ArrayList<>();
	private final List<HealingEvent> pending = new ArrayList<>();
	private final List<Map<String, Object>> failures = new ArrayList<>();
	private final List<String> pendingFailures = new ArrayList<>();

	public SelfHealingEngine(SelfHealingConfig config, HealingStore store) {
		this(config, store, HealingRules.defaults());
	}

	public SelfHealingEngine(SelfHealingConfig config, HealingStore store, List<HealingRule> rules) {
		this.config = config;
		this.store = store;
		this.rules = rules.stream().filter(r -> config.isRuleEnabled(r.name())).collect(Collectors.toList());
	}

	/** Motor compartido por toda la ejecucion. */
	public static synchronized SelfHealingEngine getInstance() {
		if (instance == null) {
			SelfHealingConfig config = SelfHealingConfig.load();
			instance = new SelfHealingEngine(config,
					config.isPersist() ? new HealingStore(config.getDirectory()) : new HealingStore());
		}
		return instance;
	}

	// ------------------------------------------------------------------ API

	/** Devuelve el localizador a usar: el original si existe, o su reparacion. */
	public synchronized By resolve(WebDriver driver, By locator, boolean multiple) {
		if (!config.isEnabled()) {
			return locator;
		}
		String key = locator.toString();
		List<WebElement> found;
		try {
			found = new WebDriverWait(driver, Duration.ofSeconds(config.getPrimaryTimeoutSeconds()))
					.pollingEvery(Duration.ofMillis(250))
					.until(d -> {
						List<WebElement> list = d.findElements(locator);
						return list.isEmpty() ? null : list;
					});
		} catch (TimeoutException e) {
			By healed = heal(driver, locator, multiple);
			if (healed == null) {
				Map<String, Object> failure = new LinkedHashMap<>();
				failure.put("selector", key);
				failure.put("url", safeUrl(driver));
				failures.add(failure);
				pendingFailures.add("Self-healing: ninguna regla reparo '" + key + "' en " + safeUrl(driver));
				return locator;
			}
			return healed;
		}
		recordFingerprint(driver, key, found.get(0));
		return locator;
	}

	/** Aplica las reglas y devuelve el mejor localizador valido, o null. */
	public synchronized By heal(WebDriver driver, By locator, boolean multiple) {
		String key = locator.toString();
		HealingContext ctx = new HealingContext(driver, locator, store.fingerprint(key), store.repair(key), multiple,
				config);
		HealingCandidate best = null;
		double bestScore = -1;
		Set<String> evaluated = new HashSet<>();
		evaluated.add(key);

		for (HealingRule rule : rules) {
			List<HealingCandidate> candidates;
			try {
				candidates = rule.candidates(ctx);
			} catch (WebDriverException | ClassCastException e) {
				continue;
			}
			for (HealingCandidate candidate : candidates) {
				if (!evaluated.add(candidate.getLocator().toString())) {
					continue;
				}
				Double score = score(driver, candidate, ctx);
				if (score == null) {
					if ("cache".equals(rule.name())) {
						store.forgetRepair(key);
					}
					continue;
				}
				if (score > bestScore) {
					bestScore = score;
					best = candidate;
				}
			}
			if (bestScore >= config.getHighConfidence()) {
				break;
			}
		}

		if (best == null || bestScore < config.getMinConfidence()) {
			return null;
		}
		String strategy = best.getLocator().toString().startsWith("By.xpath") ? "xpath" : "css";
		String selector = best.getLocator().toString().replaceFirst("^By\\.\\w+:\\s*", "");
		store.saveRepair(key, strategy, selector, best.getRule(), bestScore);
		HealingEvent event = new HealingEvent(key, best.getLocator().toString(), best.getRule(), bestScore, multiple,
				safeUrl(driver));
		events.add(event);
		pending.add(event);
		System.out.println("[self-healing] " + event.describe());
		return best.getLocator();
	}

	// ------------------------------------------------------------- internos

	private Double score(WebDriver driver, HealingCandidate candidate, HealingContext ctx) {
		try {
			List<WebElement> matches = driver.findElements(candidate.getLocator());
			if (matches.isEmpty() || (matches.size() > 1 && !ctx.isMultiple())) {
				return null;
			}
			if (candidate.getDirectScore() != null) {
				return candidate.getDirectScore();
			}
			if (ctx.getFingerprint().isEmpty()) {
				return candidate.getConfidence();
			}
			Map<String, String> current = Fingerprint
					.clean(((JavascriptExecutor) driver).executeScript(Fingerprint.JS_OF_ELEMENT, matches.get(0)));
			return candidate.getConfidence() * (0.4 + 0.6 * Fingerprint.similarity(ctx.getFingerprint(), current));
		} catch (WebDriverException e) {
			return null; // selector invalido o elemento obsoleto
		}
	}

	private void recordFingerprint(WebDriver driver, String key, WebElement element) {
		try {
			store.saveFingerprint(key,
					Fingerprint.clean(((JavascriptExecutor) driver).executeScript(Fingerprint.JS_OF_ELEMENT, element)));
		} catch (WebDriverException e) {
			// el elemento cambio entre la busqueda y la lectura: se intentara en el proximo uso
		}
	}

	private static String safeUrl(WebDriver driver) {
		try {
			return driver.getCurrentUrl();
		} catch (WebDriverException e) {
			return "";
		}
	}

	// ------------------------------------------------------------ reportes

	/** Mensajes de reparaciones/fallos ocurridos desde la ultima llamada (para el log del paso). */
	public synchronized List<String> drainStepMessages() {
		List<String> out = pending.stream().map(HealingEvent::describe).collect(Collectors.toList());
		out.addAll(pendingFailures);
		pending.clear();
		pendingFailures.clear();
		return out;
	}

	public synchronized List<HealingEvent> getEvents() {
		return new ArrayList<>(events);
	}

	public synchronized List<Map<String, Object>> getFailures() {
		return new ArrayList<>(failures);
	}

	public synchronized List<String> suggestions() {
		Map<String, HealingEvent> unique = new LinkedHashMap<>();
		events.forEach(e -> unique.putIfAbsent(e.getOriginalLocator(), e)); // la primera reparacion indica la regla real
		return unique.values().stream().map(HealingEvent::suggestion).collect(Collectors.toList());
	}

	public List<String> getRuleNames() {
		return rules.stream().map(HealingRule::name).collect(Collectors.toList());
	}

	public SelfHealingConfig getConfig() {
		return config;
	}

	public HealingStore getStore() {
		return store;
	}

	/** Persiste huellas/reparaciones, escribe el resumen JSON e imprime las sugerencias. */
	public synchronized void finish() {
		if (config.isPersist()) {
			store.save();
		}
		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("habilitado", config.isEnabled());
		summary.put("reglas", getRuleNames());
		summary.put("reparaciones", events.stream().map(HealingEvent::toMap).collect(Collectors.toList()));
		summary.put("no_reparados", failures);
		summary.put("sugerencias", suggestions());
		Path report = config.getReportFile();
		try {
			if (report.getParent() != null) {
				Files.createDirectories(report.getParent());
			}
			Files.write(report, (new Json().toJson(summary) + "\n").getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			System.err.println("[self-healing] No se pudo escribir " + report + ": " + e.getMessage());
		}
		if (!events.isEmpty() || !failures.isEmpty()) {
			System.out.println("========================= self-healing =========================");
			suggestions().forEach(s -> System.out.println("REPARADO    " + s));
			failures.forEach(f -> System.out.println("NO REPARADO '" + f.get("selector") + "' en " + f.get("url")));
			System.out.println("Detalle: " + report.toAbsolutePath());
		}
	}
}
