package com.ainative.framework.driver;

import com.ainative.framework.config.ConfigReader;
import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;

public final class DriverFactory {
    private DriverFactory() {}

    public static WebDriver createDriver() {
        String browser = ConfigReader.get("browser");
        if (browser == null || browser.equalsIgnoreCase("chrome")) {
            WebDriverManager.chromedriver().setup();
            boolean isLinuxOrCi = "true".equalsIgnoreCase(System.getenv("CI"))
                    || "true".equalsIgnoreCase(System.getenv("GITHUB_ACTIONS"))
                    || System.getProperty("os.name", "").toLowerCase().contains("linux");
            boolean headless = isLinuxOrCi || ConfigReader.getBoolean("headless", false);
            return new ChromeDriver(BrowserOptions.chrome(headless));
        }
        throw new IllegalArgumentException("Unsupported browser: " + browser);
    }
}