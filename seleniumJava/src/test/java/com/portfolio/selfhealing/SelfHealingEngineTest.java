package com.portfolio.selfhealing;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.portfolio.utils.selfhealing.Fingerprint;
import com.portfolio.utils.selfhealing.HealingEvent;
import com.portfolio.utils.selfhealing.HealingStore;
import com.portfolio.utils.selfhealing.LocatorIntent;
import com.portfolio.utils.selfhealing.SelfHealingConfig;
import com.portfolio.utils.selfhealing.SelfHealingEngine;

import io.github.bonigarcia.wdm.WebDriverManager;

/** Pruebas del motor de self-healing con DOMs controlados (no requieren red). */
public class SelfHealingEngineTest {

	private WebDriver driver;
	private Path dir;
	private SelfHealingEngine engine;

	@BeforeClass
	public void openBrowser() {
		ChromeOptions options = new ChromeOptions();
		String chromeBin = System.getenv("CHROME_BIN");
		String chromeDriver = System.getenv("CHROMEDRIVER_PATH");
		if (chromeBin != null && chromeDriver != null) {
			options.setBinary(chromeBin);
			System.setProperty("webdriver.chrome.driver", chromeDriver);
		} else {
			WebDriverManager.chromedriver().setup();
		}
		options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage");
		driver = new ChromeDriver(options);
	}

	@AfterClass(alwaysRun = true)
	public void closeBrowser() {
		if (driver != null) {
			driver.quit();
		}
	}

	@BeforeMethod
	public void newEngine() throws IOException {
		dir = Files.createTempDirectory("self-healing");
		engine = newEngine(new SelfHealingConfig());
	}

	private SelfHealingEngine newEngine(SelfHealingConfig config) {
		config.with("selfhealing.primaryTimeoutSeconds", 0).with("selfhealing.enabled", true)
				.with("selfhealing.report", dir.resolve("self-healing.json"));
		return new SelfHealingEngine(config, new HealingStore(dir));
	}

	private void html(String body) {
		driver.get("about:blank");
		((JavascriptExecutor) driver).executeScript("document.body.innerHTML = arguments[0];", body);
	}

	private String lastRule() {
		return engine.getEvents().get(engine.getEvents().size() - 1).getRule();
	}

	// ------------------------------------------------------------ unidades puras

	@Test
	public void interpretaLocalizadores() {
		LocatorIntent css = LocatorIntent.of(By.cssSelector("form > input#first-name.campo"));
		assertEquals(css.getTag(), "input");
		assertEquals(css.getAttributes().get("id"), "first-name");
		assertEquals(css.getClasses(), Arrays.asList("campo"));

		LocatorIntent xpath = LocatorIntent
				.of(By.xpath("//div[contains(@class,'react-datepicker__day') and text()='15']"));
		assertEquals(xpath.getTag(), "div");
		assertEquals(xpath.getClasses(), Arrays.asList("react-datepicker__day"));
		assertEquals(xpath.getText(), "15");

		assertEquals(LocatorIntent.of(By.id("firstName")).getIdentities().get("id"), "firstName");
		assertTrue(LocatorIntent.namingVariants("firstName").contains("first-name"));
	}

	@Test
	public void similitudDeHuellas() {
		Map<String, String> base = new HashMap<>();
		base.put("tag", "button");
		base.put("id", "submit");
		base.put("text", "Submit");
		Map<String, String> renamed = new HashMap<>(base);
		renamed.put("id", "send-form");
		Map<String, String> other = new HashMap<>();
		other.put("tag", "a");
		other.put("id", "close");
		other.put("text", "Close");
		assertEquals(Fingerprint.similarity(base, base), 1.0);
		assertTrue(Fingerprint.similarity(base, renamed) > 0.65);
		assertTrue(Fingerprint.similarity(base, other) < 0.4);
	}

	// ------------------------------------------------------------------- reglas

	@Test
	public void noReparaSiElLocalizadorFunciona() {
		html("<input id='firstName'>");
		By original = By.id("firstName");
		assertEquals(engine.resolve(driver, original, false), original);
		assertTrue(engine.getEvents().isEmpty());
		assertEquals(engine.getStore().fingerprint(original.toString()).get("id"), "firstName");
	}

	@Test
	public void reglaIntercambioAtributo() {
		html("<input name='userEmail'>");
		By healed = engine.resolve(driver, By.id("userEmail"), false);
		assertEquals(driver.findElements(healed).size(), 1);
		assertEquals(lastRule(), "intercambio_atributo");
	}

	@Test
	public void reglaVarianteNombre() {
		html("<input id='first-name'><input id='last-name'>");
		By healed = engine.resolve(driver, By.id("firstName"), false);
		assertEquals(driver.findElement(healed).getAttribute("id"), "first-name");
		assertEquals(lastRule(), "variante_nombre");
	}

	@Test
	public void reglaRelajarEtiqueta() {
		html("<div id='closeLargeModal' role='button'>Close</div>");
		engine.resolve(driver, By.xpath("//button[@id='closeLargeModal']"), false);
		assertEquals(lastRule(), "relajar_etiqueta");
	}

	@Test
	public void reglaCoincidenciaParcial() {
		html("<input id='react-select-6-input-field'>");
		engine.resolve(driver, By.id("react-select-6-input"), false);
		assertEquals(lastRule(), "coincidencia_parcial");
	}

	@Test
	public void reglaTextoDesdeXpath() {
		html("<div class='rdp-day'>15</div><div class='rdp-day'>16</div>");
		By healed = engine.resolve(driver,
				By.xpath("//div[contains(@class,'react-datepicker__day') and text()='15']"), false);
		assertEquals(driver.findElement(healed).getText(), "15");
		assertEquals(lastRule(), "texto");
	}

	@Test
	public void reglaHuellaConLineaBase() {
		html("<button id='submit' class='btn btn-primary'>Submit</button><button id='reset'>Reset</button>");
		By original = By.id("submit");
		engine.resolve(driver, original, false);
		html("<button id='send-form' class='btn btn-primary'>Submit</button><button id='reset'>Reset</button>");
		By healed = engine.resolve(driver, original, false);
		assertEquals(driver.findElement(healed).getText(), "Submit");
		assertTrue(Arrays.asList("texto", "similitud").contains(lastRule()), lastRule());
	}

	@Test
	public void reglaSimilitudEnListas() {
		html("<div class='card-body'>A</div><div class='card-body'>B</div>");
		By original = By.className("card-body");
		engine.resolve(driver, original, true);
		html("<div class='card-content'>A</div><div class='card-content'>B</div><footer>C</footer>");
		By healed = engine.resolve(driver, original, true);
		assertEquals(driver.findElements(healed).size(), 2);
	}

	@Test
	public void cacheReutilizaReparacion() {
		html("<input name='userEmail'>");
		engine.resolve(driver, By.id("userEmail"), false);
		engine.resolve(driver, By.id("userEmail"), false);
		assertEquals(lastRule(), "cache");
		engine.finish();
		assertEquals(new HealingStore(dir).repair(By.id("userEmail").toString()).get("regla"),
				"intercambio_atributo");
		assertTrue(Files.exists(dir.resolve("self-healing.json")));
	}

	// ------------------------------------------------------------- salvaguardas

	@Test
	public void noAdivinaSiHayAmbiguedad() {
		html("<button class='btn'>Add</button><button class='btn'>Add</button>");
		By original = By.id("add");
		assertEquals(engine.resolve(driver, original, false), original);
		assertTrue(engine.getEvents().isEmpty());
		assertEquals(engine.getFailures().size(), 1);
	}

	@Test
	public void deshabilitadoNoRepara() {
		SelfHealingEngine off = newEngine(new SelfHealingConfig());
		off.getConfig().with("selfhealing.enabled", false);
		html("<input name='userEmail'>");
		By original = By.id("userEmail");
		assertEquals(off.resolve(driver, original, false), original);
		assertTrue(off.getEvents().isEmpty());
	}

	@Test
	public void reglasConfigurables() {
		SelfHealingEngine custom = newEngine(new SelfHealingConfig().with("selfhealing.rule.intercambio_atributo",
				false));
		assertTrue(!custom.getRuleNames().contains("intercambio_atributo"));
		html("<input name='userEmail'>");
		assertNull(custom.heal(driver, By.id("userEmail"), false));
		html("<input id='user-email'>");
		assertNotNull(custom.heal(driver, By.id("userEmail"), false));
		HealingEvent event = custom.getEvents().get(0);
		assertEquals(event.getRule(), "variante_nombre");
	}
}
