package com.ainative.framework.security;

import org.openqa.selenium.*;

public class DOMSanitizationChecker {
    private final WebDriver driver;
    public DOMSanitizationChecker(WebDriver driver) { this.driver = driver; }

    public boolean hasNoExecutableScriptElements() {
        return driver.findElements(By.cssSelector("script")).isEmpty();
    }

    public boolean hasNoInlineEventHandlers() {
        Object result = ((JavascriptExecutor) driver).executeScript(
            "return [...document.querySelectorAll('*')].some(el => " +
            "[...el.attributes].some(a => /^on/i.test(a.name)));");
        return !Boolean.TRUE.equals(result);
    }
}
