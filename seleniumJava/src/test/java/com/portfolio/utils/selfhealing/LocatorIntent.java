package com.portfolio.utils.selfhealing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openqa.selenium.By;

/** "Intencion" de un localizador {@link By}: etiqueta, atributos, clases y texto esperados. */
public class LocatorIntent {

	public static final List<String> IDENTITY_ATTRIBUTES = Arrays.asList("id", "data-test", "data-testid",
			"data-qa", "data-cy", "name");

	private static final Pattern BY_FORMAT = Pattern.compile("^By\\.(\\w+):\\s*(.*)$", Pattern.DOTALL);
	private static final Pattern XPATH_TAG = Pattern.compile("^\\(?/{1,2}([\\w-]+|\\*)");
	private static final Pattern XPATH_ATTR = Pattern.compile("@([\\w-]+)\\s*=\\s*(?:'([^']*)'|\"([^\"]*)\")");
	private static final Pattern XPATH_CONTAINS_CLASS = Pattern
			.compile("contains\\(\\s*@class\\s*,\\s*(?:'([^']*)'|\"([^\"]*)\")\\s*\\)");
	private static final Pattern XPATH_TEXT = Pattern
			.compile("(?:text\\(\\)|normalize-space\\([^)]*\\)|\\.)\\s*=\\s*(?:'([^']*)'|\"([^\"]*)\")");
	private static final Pattern CSS_ATTR = Pattern
			.compile("\\[\\s*([\\w-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\]\\s]+))\\s*\\]");
	private static final Pattern CSS_ID = Pattern.compile("#([\\w-]+)");
	private static final Pattern CSS_CLASS = Pattern.compile("\\.([\\w-]+)");
	private static final Pattern CSS_TAG = Pattern.compile("^([a-zA-Z][\\w-]*)");

	private final String strategy;
	private final String value;
	private String tag = "";
	private String text = "";
	private final Map<String, String> attributes = new LinkedHashMap<>();
	private final List<String> classes = new ArrayList<>();

	private LocatorIntent(String strategy, String value) {
		this.strategy = strategy;
		this.value = value;
	}

	public static LocatorIntent of(By by) {
		Matcher m = BY_FORMAT.matcher(by.toString());
		if (!m.matches()) {
			return new LocatorIntent("unknown", by.toString());
		}
		LocatorIntent intent = new LocatorIntent(m.group(1), m.group(2).trim());
		intent.parse();
		return intent;
	}

	private void parse() {
		switch (strategy) {
		case "id":
		case "name":
			attributes.put(strategy, value);
			break;
		case "className":
			classes.addAll(Arrays.asList(value.split("\\s+")));
			break;
		case "tagName":
			tag = value.toLowerCase();
			break;
		case "linkText":
		case "partialLinkText":
			tag = "a";
			text = value;
			break;
		case "xpath":
			parseXpath();
			break;
		case "cssSelector":
			parseCss();
			break;
		default:
			break;
		}
	}

	private void parseXpath() {
		String[] steps = value.split("/(?![^\\[]*\\])");
		String last = steps.length > 0 ? "/" + steps[steps.length - 1] : value;
		Matcher t = XPATH_TAG.matcher(last.startsWith("//") ? last : "/" + last);
		if (t.find() && !"*".equals(t.group(1))) {
			tag = t.group(1).toLowerCase();
		}
		Matcher a = XPATH_ATTR.matcher(last);
		while (a.find()) {
			String v = a.group(2) != null ? a.group(2) : a.group(3);
			if ("class".equals(a.group(1))) {
				classes.addAll(Arrays.asList(v.trim().split("\\s+")));
			} else {
				attributes.put(a.group(1), v);
			}
		}
		Matcher c = XPATH_CONTAINS_CLASS.matcher(last);
		while (c.find()) {
			classes.add((c.group(1) != null ? c.group(1) : c.group(2)).trim());
		}
		Matcher tx = XPATH_TEXT.matcher(last);
		if (tx.find()) {
			text = tx.group(1) != null ? tx.group(1) : tx.group(2);
		}
	}

	private void parseCss() {
		String[] parts = value.trim().split("\\s*(?:>|\\+|~|\\s)\\s*(?![^\\[]*\\])");
		String last = parts[parts.length - 1];
		Matcher a = CSS_ATTR.matcher(last);
		while (a.find()) {
			String v = a.group(2) != null ? a.group(2) : a.group(3) != null ? a.group(3) : a.group(4);
			attributes.put(a.group(1).toLowerCase(), v);
		}
		String rest = CSS_ATTR.matcher(last).replaceAll(" ");
		Matcher t = CSS_TAG.matcher(rest);
		if (t.find()) {
			tag = t.group(1).toLowerCase();
		}
		Matcher id = CSS_ID.matcher(rest);
		if (id.find()) {
			attributes.putIfAbsent("id", id.group(1));
		}
		Matcher c = CSS_CLASS.matcher(rest);
		while (c.find()) {
			classes.add(c.group(1));
		}
	}

	/** Pares atributo/valor que identifican al elemento (id, data-test, name...). */
	public Map<String, String> getIdentities() {
		Map<String, String> ids = new LinkedHashMap<>();
		attributes.forEach((k, v) -> {
			if (IDENTITY_ATTRIBUTES.contains(k) && v != null && !v.isEmpty()) {
				ids.put(k, v);
			}
		});
		return ids;
	}

	public String getStrategy() {
		return strategy;
	}

	public String getValue() {
		return value;
	}

	public String getTag() {
		return tag;
	}

	public String getText() {
		return text;
	}

	public Map<String, String> getAttributes() {
		return attributes;
	}

	public List<String> getClasses() {
		return classes;
	}

	// ----------------------------------------------------------- utilidades

	public static String css(String tag, String attribute, String value) {
		return css(tag, attribute, value, "=", false);
	}

	public static String css(String tag, String attribute, String value, String operator, boolean ignoreCase) {
		String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
		return (tag == null ? "" : tag) + "[" + attribute + operator + "\"" + escaped + "\"" + (ignoreCase ? " i" : "")
				+ "]";
	}

	public static String xpathLiteral(String text) {
		if (!text.contains("'")) {
			return "'" + text + "'";
		}
		if (!text.contains("\"")) {
			return "\"" + text + "\"";
		}
		return "concat('" + text.replace("'", "',\"'\",'") + "')";
	}

	/** 'firstName', 'first-name' o 'first_name' -> [first, name]. */
	public static List<String> tokens(String value) {
		String split = value.replaceAll("([a-z0-9])([A-Z])", "$1 $2");
		List<String> out = new ArrayList<>();
		for (String t : split.split("[\\s_\\-.:]+")) {
			if (!t.isEmpty()) {
				out.add(t.toLowerCase());
			}
		}
		return out;
	}

	/** Variantes de convencion de nombres: kebab, snake, camel, Pascal y todo junto. */
	public static List<String> namingVariants(String value) {
		List<String> t = tokens(value);
		List<String> out = new ArrayList<>();
		if (t.isEmpty()) {
			return out;
		}
		StringBuilder camel = new StringBuilder(t.get(0));
		StringBuilder pascal = new StringBuilder();
		for (int i = 0; i < t.size(); i++) {
			String cap = Character.toUpperCase(t.get(i).charAt(0)) + t.get(i).substring(1);
			if (i > 0) {
				camel.append(cap);
			}
			pascal.append(cap);
		}
		for (String v : Arrays.asList(String.join("-", t), String.join("_", t), camel.toString(), pascal.toString(),
				String.join("", t))) {
			if (!v.equals(value) && !out.contains(v)) {
				out.add(v);
			}
		}
		return out;
	}
}
