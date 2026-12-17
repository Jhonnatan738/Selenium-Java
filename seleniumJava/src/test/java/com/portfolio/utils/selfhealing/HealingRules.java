package com.portfolio.utils.selfhealing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

/**
 * Reglas de self-healing incluidas. El orden de {@link #defaults()} es la prioridad.
 * Los nombres coinciden con los del proyecto de Playwright para que los reportes sean comparables.
 */
public final class HealingRules {

	private HealingRules() {
	}

	public static List<HealingRule> defaults() {
		return Arrays.asList(new CacheRule(), new FingerprintRule(), new AttributeSwapRule(), new NamingVariantRule(),
				new RelaxTagRule(), new PartialMatchRule(), new TextRule(), new SimilarityRule());
	}

	/** Reconstruye un By a partir de su forma serializada en el almacen. */
	static By toBy(String strategy, String selector) {
		return "xpath".equals(strategy) ? By.xpath(selector) : By.cssSelector(selector);
	}

	private static String tagOf(Map<String, String> fp, LocatorIntent intent) {
		return fp.getOrDefault("tag", intent.getTag());
	}

	/** 1. Reutiliza una reparacion exitosa de ejecuciones anteriores. */
	public static class CacheRule implements HealingRule {
		public String name() {
			return "cache";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			Object selector = ctx.getCachedRepair().get("selector");
			if (selector == null) {
				return Collections.emptyList();
			}
			String strategy = String.valueOf(ctx.getCachedRepair().getOrDefault("estrategia", "css"));
			return Collections.singletonList(new HealingCandidate(toBy(strategy, selector.toString()), name(), 0.95));
		}
	}

	/** 2. Busca por los atributos estables registrados en la huella del elemento. */
	public static class FingerprintRule implements HealingRule {
		public String name() {
			return "huella";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			Map<String, String> fp = ctx.getFingerprint();
			List<HealingCandidate> out = new ArrayList<>();
			String tag = fp.getOrDefault("tag", "");
			for (String attr : Arrays.asList("data-test", "data-testid", "id", "name", "aria-label", "placeholder")) {
				String v = fp.get(attr);
				if (v != null) {
					// textos con numeros ("3 items") suelen ser dinamicos: menos confiables
					boolean dynamic = (attr.equals("aria-label") || attr.equals("placeholder")) && v.matches(".*\\d.*");
					out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, attr, v)), name(),
							dynamic ? 0.7 : 0.9));
				}
			}
			if (fp.containsKey("value") && "input".equals(tag)) {
				out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, "value", fp.get("value"))), name(),
						0.8));
			}
			return out;
		}
	}

	/** 3. El mismo valor en otro atributo de identidad (id <-> data-test <-> name ...). */
	public static class AttributeSwapRule implements HealingRule {
		public String name() {
			return "intercambio_atributo";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			List<HealingCandidate> out = new ArrayList<>();
			String tag = ctx.getIntent().getTag();
			ctx.getIntent().getIdentities().forEach((attr, value) -> {
				for (String other : LocatorIntent.IDENTITY_ATTRIBUTES) {
					if (!other.equals(attr)) {
						out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, other, value)), name(),
								0.85));
					}
				}
			});
			return out;
		}
	}

	/** 4. Cambio de convencion de nombres (firstName <-> first-name <-> first_name). */
	public static class NamingVariantRule implements HealingRule {
		public String name() {
			return "variante_nombre";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			List<HealingCandidate> out = new ArrayList<>();
			String tag = ctx.getIntent().getTag();
			ctx.getIntent().getIdentities().forEach((attr, value) -> {
				for (String variant : LocatorIntent.namingVariants(value)) {
					out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, attr, variant)), name(), 0.8));
					for (String other : LocatorIntent.IDENTITY_ATTRIBUTES) {
						if (!other.equals(attr)) {
							out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, other, variant)), name(),
									0.75));
						}
					}
				}
			});
			return out;
		}
	}

	/** 5. El elemento cambio de etiqueta (input -> button) pero conserva atributos y clases. */
	public static class RelaxTagRule implements HealingRule {
		public String name() {
			return "relajar_etiqueta";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			LocatorIntent i = ctx.getIntent();
			if (i.getTag().isEmpty() || (i.getAttributes().isEmpty() && i.getClasses().isEmpty())) {
				return Collections.emptyList();
			}
			StringBuilder css = new StringBuilder();
			i.getAttributes().forEach((k, v) -> css.append(LocatorIntent.css("", k, v)));
			i.getClasses().forEach(c -> css.append('.').append(c));
			return Collections.singletonList(new HealingCandidate(By.cssSelector(css.toString()), name(), 0.8));
		}
	}

	/** 6. El valor de identidad gano un prefijo/sufijo o perdio una parte. */
	public static class PartialMatchRule implements HealingRule {
		public String name() {
			return "coincidencia_parcial";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			List<HealingCandidate> out = new ArrayList<>();
			String tag = ctx.getIntent().getTag();
			ctx.getIntent().getIdentities().forEach((attr, value) -> {
				out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, attr, value, "*=", true)), name(),
						0.65));
				List<String> tokens = LocatorIntent.tokens(value);
				if (tokens.size() >= 3) {
					String tail = String.join("-", tokens.subList(tokens.size() - 2, tokens.size()));
					out.add(new HealingCandidate(By.cssSelector(LocatorIntent.css(tag, attr, tail, "*=", true)), name(),
							0.55));
				}
			});
			// Clases: el contenedor conserva al menos una de sus clases originales.
			if (ctx.getIntent().getClasses().size() > 1) {
				for (String cls : ctx.getIntent().getClasses()) {
					out.add(new HealingCandidate(By.cssSelector(tag + "." + cls), name(), 0.6));
				}
			}
			return out;
		}
	}

	/** 7. Ubica el elemento por su texto visible (huella o texto del propio XPath). */
	public static class TextRule implements HealingRule {
		public String name() {
			return "texto";
		}

		public List<HealingCandidate> candidates(HealingContext ctx) {
			String text = ctx.getFingerprint().getOrDefault("text", ctx.getIntent().getText());
			if (text == null || text.isEmpty()) {
				return Collections.emptyList();
			}
			String literal = LocatorIntent.xpathLiteral(text);
			String tag = tagOf(ctx.getFingerprint(), ctx.getIntent());
			List<HealingCandidate> out = new ArrayList<>();
			if (!tag.isEmpty()) {
				out.add(new HealingCandidate(By.xpath("//" + tag + "[normalize-space(.)=" + literal + "]"), name(), 0.75));
			}
			out.add(new HealingCandidate(By.xpath("//*[self::button or self::a or @role='button' or @type='submit']"
					+ "[normalize-space(.)=" + literal + "]"), name(), 0.7));
			return out;
		}
	}

	/** 8. Escanea el DOM y elige el elemento mas parecido a la huella (con margen anti-ambiguedad). */
	public static class SimilarityRule implements HealingRule {
		public String name() {
			return "similitud";
		}

		@SuppressWarnings("unchecked")
		public List<HealingCandidate> candidates(HealingContext ctx) {
			Map<String, String> base = ctx.getFingerprint();
			if (base.isEmpty()) {
				return Collections.emptyList();
			}
			JavascriptExecutor js = (JavascriptExecutor) ctx.getDriver();
			List<Object> scanned = (List<Object>) js.executeScript(Fingerprint.JS_SCAN, ctx.getConfig().getScanLimit());
			double best = -1;
			double second = -1;
			long bestIndex = -1;
			for (Object o : scanned) {
				Map<String, Object> item = (Map<String, Object>) o;
				double score = Fingerprint.similarity(base, Fingerprint.clean(item.get("huella")));
				// ">=": ante un empate gana el elemento mas profundo (un contenedor con el mismo texto es menos especifico)
				if (score >= best) {
					second = best;
					best = score;
					bestIndex = ((Number) item.get("indice")).longValue();
				} else if (score > second) {
					second = score;
				}
			}
			if (bestIndex < 0 || best < ctx.getConfig().getSimilarityThreshold()) {
				return Collections.emptyList();
			}
			if (!ctx.isMultiple() && best - second < ctx.getConfig().getAmbiguityMargin()) {
				return Collections.emptyList(); // dos elementos casi igual de parecidos: no adivinar
			}
			Object selector = js.executeScript(Fingerprint.JS_UNIQUE_SELECTOR, bestIndex, ctx.isMultiple());
			if (selector == null) {
				return Collections.emptyList();
			}
			return Collections
					.singletonList(new HealingCandidate(By.cssSelector(selector.toString()), name(), 1.0, best));
		}
	}
}
