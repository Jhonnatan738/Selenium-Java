package com.portfolio.utils.selfhealing;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import org.openqa.selenium.json.Json;
import org.openqa.selenium.json.TypeToken;

/** Persistencia de huellas (linea base) y reparaciones entre ejecuciones. */
public class HealingStore {

	private static final Json JSON = new Json();
	private static final Type MAP_OF_MAPS = new TypeToken<Map<String, Map<String, Object>>>() {
	}.getType();

	private final Path directory;
	private final Map<String, Map<String, Object>> fingerprints;
	private final Map<String, Map<String, Object>> repairs;
	private boolean dirty;

	/** Almacen solo en memoria. */
	public HealingStore() {
		this(null);
	}

	public HealingStore(Path directory) {
		this.directory = directory;
		this.fingerprints = read("huellas.json");
		this.repairs = read("reparaciones.json");
	}

	private Map<String, Map<String, Object>> read(String file) {
		if (directory == null || !Files.exists(directory.resolve(file))) {
			return new TreeMap<>();
		}
		try {
			Map<String, Map<String, Object>> data = JSON
					.toType(new String(Files.readAllBytes(directory.resolve(file)), StandardCharsets.UTF_8), MAP_OF_MAPS);
			return data == null ? new TreeMap<>() : new TreeMap<>(data);
		} catch (IOException | RuntimeException e) {
			System.err.println("[self-healing] Ignorando " + file + " corrupto: " + e.getMessage());
			return new TreeMap<>();
		}
	}

	public synchronized Map<String, String> fingerprint(String locator) {
		return Fingerprint.clean(fingerprints.get(locator));
	}

	public synchronized void saveFingerprint(String locator, Map<String, String> fingerprint) {
		if (!fingerprint.isEmpty() && !fingerprint.equals(fingerprint(locator))) {
			fingerprints.put(locator, new TreeMap<>(fingerprint));
			dirty = true;
		}
	}

	public synchronized Map<String, Object> repair(String locator) {
		return repairs.getOrDefault(locator, new LinkedHashMap<>());
	}

	public synchronized void saveRepair(String original, String repairedBy, String repaired, String rule,
			double confidence) {
		Map<String, Object> previous = repairs.get(original);
		long times = 1;
		if (previous != null && repaired.equals(previous.get("selector"))) {
			times = ((Number) previous.getOrDefault("veces", 0)).longValue() + 1;
			if ("cache".equals(rule)) {
				// se conserva la regla que hizo la reparacion original
				rule = String.valueOf(previous.getOrDefault("regla", rule));
				confidence = ((Number) previous.getOrDefault("confianza", confidence)).doubleValue();
			}
		}
		Map<String, Object> entry = new LinkedHashMap<>();
		entry.put("estrategia", repairedBy);
		entry.put("selector", repaired);
		entry.put("regla", rule);
		entry.put("confianza", Math.round(confidence * 1000) / 1000.0);
		entry.put("veces", times);
		entry.put("ultima_vez", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
		repairs.put(original, entry);
		dirty = true;
	}

	public synchronized void forgetRepair(String original) {
		if (repairs.remove(original) != null) {
			dirty = true;
		}
	}

	public synchronized void save() {
		if (directory == null || !dirty) {
			return;
		}
		try {
			Files.createDirectories(directory);
			Files.write(directory.resolve("huellas.json"),
					(JSON.toJson(fingerprints) + "\n").getBytes(StandardCharsets.UTF_8));
			Files.write(directory.resolve("reparaciones.json"),
					(JSON.toJson(repairs) + "\n").getBytes(StandardCharsets.UTF_8));
			dirty = false;
		} catch (IOException e) {
			System.err.println("[self-healing] No se pudo guardar el almacen: " + e.getMessage());
		}
	}
}
