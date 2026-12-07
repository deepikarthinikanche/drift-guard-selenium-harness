package com.ainative.framework.driver;

import org.openqa.selenium.chrome.ChromeOptions;

public final class BrowserOptions {
    private BrowserOptions() {}

    public static ChromeOptions chrome(boolean headless) {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1440,1000", "--disable-notifications");
        if (headless) {
            options.addArguments(
                    "--headless=new",
                    "--no-sandbox",
                    "--disable-dev-shm-usage",
                    "--disable-gpu");
        }
        return options;
    }
}