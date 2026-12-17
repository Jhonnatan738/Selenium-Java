package com.portfolio.utils.selfhealing;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Huella de un elemento (atributos estables) y similitud ponderada entre huellas. */
public final class Fingerprint {

	private Fingerprint() {
	}

	private static final Map<String, Double> WEIGHTS = new HashMap<>();
	static {
		WEIGHTS.put("id", 3.0);
		WEIGHTS.put("data-test", 3.0);
		WEIGHTS.put("data-testid", 3.0);
		WEIGHTS.put("name", 2.0);
		WEIGHTS.put("text", 3.0);
		WEIGHTS.put("aria-label", 2.0);
		WEIGHTS.put("placeholder", 2.0);
		WEIGHTS.put("value", 1.5);
		WEIGHTS.put("tag", 1.5);
		WEIGHTS.put("class", 1.5);
		WEIGHTS.put("type", 1.0);
		WEIGHTS.put("role", 1.0);
		WEIGHTS.put("href", 1.0);
	}
	private static final List<String> IDENTITY = Arrays.asList("id", "data-test", "data-testid", "name");
	private static final List<String> TEXTUAL = Arrays.asList("text", "aria-label", "placeholder", "value");

	private static final String FN = "const huella = el => {"
			+ " const a = n => (el.getAttribute(n) || '').trim();"
			+ " const tag = el.tagName.toLowerCase();"
			+ " const tipo = (el.getAttribute('type') || '').toLowerCase();"
			+ " const esCampo = ['input', 'select', 'textarea'].includes(tag);"
			+ " const texto = (!esCampo && el.childElementCount <= 2)"
			+ "   ? (el.innerText || el.textContent || '').trim().replace(/\\s+/g, ' ').slice(0, 120) : '';"
			+ " return { tag, id: a('id'), name: a('name'), 'data-test': a('data-test'), 'data-testid': a('data-testid'),"
			+ "   class: a('class'), type: tipo, 'aria-label': a('aria-label'), placeholder: a('placeholder'),"
			+ "   role: a('role'), href: a('href'),"
			+ "   value: ['submit', 'button', 'reset'].includes(tipo) ? a('value') : '', text: texto };"
			+ "};";

	/** executeScript(JS_OF_ELEMENT, element) -> Map con la huella. */
	public static final String JS_OF_ELEMENT = FN + " return huella(arguments[0]);";

	/** executeScript(JS_SCAN, limite) -> lista de {indice, huella} de todos los elementos del body. */
	public static final String JS_SCAN = FN
			+ " const ignorar = new Set(['SCRIPT','STYLE','NOSCRIPT','TEMPLATE','svg','path','BR','META','LINK','IFRAME']);"
			+ " return [...document.querySelectorAll('body *')].slice(0, arguments[0])"
			+ "   .map((el, i) => ignorar.has(el.tagName) ? null : { indice: i, huella: huella(el) })"
			+ "   .filter(Boolean);";

	/** executeScript(JS_UNIQUE_SELECTOR, indice, grupal) -> selector CSS estable del elemento escaneado. */
	public static final String JS_UNIQUE_SELECTOR = "const el = document.querySelectorAll('body *')[arguments[0]];"
			+ " const grupal = arguments[1];"
			+ " if (!el) return null;"
			+ " const esc = v => v.replace(/\\\\/g, '\\\\\\\\').replace(/\"/g, '\\\\\"');"
			+ " const unico = s => { try { return document.querySelectorAll(s).length === 1; } catch (e) { return false; } };"
			+ " const tag = el.tagName.toLowerCase();"
			+ " for (const at of ['data-test','data-testid','data-qa','data-cy','id','name','aria-label','placeholder']) {"
			+ "   const v = el.getAttribute(at);"
			+ "   if (v) { const s = `${tag}[${at}=\"${esc(v)}\"]`; if (grupal || unico(s)) return s; }"
			+ " }"
			+ " if (grupal) return tag + [...el.classList].map(c => '.' + CSS.escape(c)).join('');"
			+ " const partes = []; let n = el;"
			+ " while (n && n.nodeType === 1 && n !== document.documentElement) {"
			+ "   let s = n.tagName.toLowerCase(); const id = n.getAttribute('id');"
			+ "   if (id && n !== el) { const c = `${s}[id=\"${esc(id)}\"]`; if (unico(c)) { partes.unshift(c); break; } }"
			+ "   const p = n.parentElement;"
			+ "   if (p) { const iguales = [...p.children].filter(c => c.tagName === n.tagName);"
			+ "     if (iguales.length > 1) s += `:nth-of-type(${iguales.indexOf(n) + 1})`; }"
			+ "   partes.unshift(s); n = p;"
			+ " }"
			+ " return partes.join(' > ');";

	/** Copia la huella quitando valores vacios. */
	@SuppressWarnings("unchecked")
	public static Map<String, String> clean(Object raw) {
		Map<String, String> out = new LinkedHashMap<>();
		if (raw instanceof Map) {
			((Map<String, Object>) raw).forEach((k, v) -> {
				if (v != null && !String.valueOf(v).isEmpty()) {
					out.put(k, String.valueOf(v));
				}
			});
		}
		return out;
	}

	/** Similitud ponderada (0..1) entre la huella base y la de un candidato. */
	public static double similarity(Map<String, String> base, Map<String, String> candidate) {
		double total = 0;
		double score = 0;

		// id / data-test / name suelen repetir el mismo valor: cuentan como un unico rasgo.
		double identityWeight = 0;
		double bestIdentity = 0;
		for (String key : IDENTITY) {
			String own = base.get(key);
			if (own == null) {
				continue;
			}
			identityWeight = Math.max(identityWeight, WEIGHTS.get(key));
			for (String other : IDENTITY) {
				String theirs = candidate.get(other);
				if (theirs != null) {
					bestIdentity = Math.max(bestIdentity, ratio(normalize(own), normalize(theirs)));
				}
			}
		}
		total += identityWeight;
		score += identityWeight * bestIdentity;

		for (Map.Entry<String, String> e : base.entrySet()) {
			Double weight = WEIGHTS.get(e.getKey());
			if (weight == null || IDENTITY.contains(e.getKey())) {
				continue;
			}
			total += weight;
			String other = candidate.getOrDefault(e.getKey(), "");
			if ("class".equals(e.getKey())) {
				score += weight * jaccard(e.getValue(), other);
			} else if (TEXTUAL.contains(e.getKey())) {
				score += weight * ratio(e.getValue().trim().toLowerCase(), other.trim().toLowerCase());
			} else {
				score += weight * (e.getValue().equals(other) ? 1 : 0);
			}
		}
		return total == 0 ? 0 : score / total;
	}

	private static String normalize(String v) {
		return v.toLowerCase().replaceAll("[^a-z0-9]", "");
	}

	private static double jaccard(String a, String b) {
		Set<String> x = new HashSet<>(Arrays.asList(a.trim().split("\\s+")));
		Set<String> y = new HashSet<>(Arrays.asList(b.trim().split("\\s+")));
		x.remove("");
		y.remove("");
		Set<String> union = new HashSet<>(x);
		union.addAll(y);
		if (union.isEmpty()) {
			return 0;
		}
		x.retainAll(y);
		return (double) x.size() / union.size();
	}

	/**
	 * Parecido de cadenas (0..1) con el algoritmo de Ratcliff/Obershelp, el mismo de
	 * difflib.SequenceMatcher en Python: asi los umbrales significan lo mismo en ambos proyectos.
	 */
	static double ratio(String a, String b) {
		if (a.isEmpty() || b.isEmpty()) {
			return 0;
		}
		if (a.equals(b)) {
			return 1;
		}
		return 2.0 * matches(a, b) / (a.length() + b.length());
	}

	private static int matches(String a, String b) {
		int bestLen = 0;
		int bestA = 0;
		int bestB = 0;
		int[] prev = new int[b.length() + 1];
		for (int i = 1; i <= a.length(); i++) {
			int[] cur = new int[b.length() + 1];
			for (int j = 1; j <= b.length(); j++) {
				if (a.charAt(i - 1) == b.charAt(j - 1)) {
					cur[j] = prev[j - 1] + 1;
					if (cur[j] > bestLen) {
						bestLen = cur[j];
						bestA = i - bestLen;
						bestB = j - bestLen;
					}
				}
			}
			prev = cur;
		}
		if (bestLen == 0) {
			return 0;
		}
		return bestLen + matches(a.substring(0, bestA), b.substring(0, bestB))
				+ matches(a.substring(bestA + bestLen), b.substring(bestB + bestLen));
	}
}
