package com.portfolio.hooks;

import com.portfolio.utils.DriverFactory;
import com.portfolio.utils.ScreenShot;
import com.portfolio.utils.selfhealing.SelfHealingEngine;

import io.cucumber.java.AfterAll;
import io.cucumber.java.AfterStep;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;

public class Hooks {

	@Before
	public void setUp() {
		if (DriverFactory.getDriver().equals(null)) {
			DriverFactory.initDriver();
		}
	}

	@AfterStep(order = 1)
	public void logSelfHealing(Scenario scenario) {
		for (String message : SelfHealingEngine.getInstance().drainStepMessages()) {
			scenario.log("⚕ " + message);
		}
	}

	@AfterAll
	public static void finishSelfHealing() {
		SelfHealingEngine.getInstance().finish();
	}

	@AfterStep
	public void addScreenshot(Scenario scenario) {
		if (DriverFactory.getDriver() != null) {
			scenario.attach(ScreenShot.takeScreenshot(DriverFactory.getDriver()), "image/png",
					scenario.getName());
		}
	}

}
