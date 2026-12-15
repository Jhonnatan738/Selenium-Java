package com.portfolio.utils;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

import io.github.bonigarcia.wdm.WebDriverManager;

public class DriverFactory {

	private static WebDriver driver;
	private static String AccessUrl = "https://demoqa.com";

	public static void initDriver() {
		ChromeOptions options = new ChromeOptions();
		String chromeBin = System.getenv("CHROME_BIN");
		String chromeDriver = System.getenv("CHROMEDRIVER_PATH");
		if (chromeBin != null && chromeDriver != null) {
			options.setBinary(chromeBin);
			System.setProperty("webdriver.chrome.driver", chromeDriver);
		} else {
			WebDriverManager.chromedriver().setup();
		}
		options.addArguments("--headless=new");
		options.addArguments("--window-size=1920,1080");
		options.addArguments("--start-maximized");
		options.addArguments("--no-sandbox");
		options.addArguments("--disable-dev-shm-usage");

		driver = new ChromeDriver(options);
		driver.get(getAccessUrl());
	}

	public static WebDriver getDriver() {
		if (driver == null) {
			initDriver();
		}
		return driver;
	}

	public static void quitDriver() {
		driver.quit();
	}

	public static String getAccessUrl() {
		return AccessUrl;
	}

	public static void setAccessUrl(String accessUrl) {
		AccessUrl = accessUrl;
	}
}
