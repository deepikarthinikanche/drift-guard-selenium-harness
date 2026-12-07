package com.ainative.framework.waits;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

public class StreamingWait {
    private final WebDriverWait wait;

    public StreamingWait(WebDriver driver, Duration timeout) {
        this.wait = new WebDriverWait(driver, timeout);
    }

    public boolean waitForStableText(By responseLocator, int stablePolls) {
        return wait.until(CustomWaitConditions.textStopsChanging(responseLocator, stablePolls));
    }
}
