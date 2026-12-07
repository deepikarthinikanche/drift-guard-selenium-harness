package com.ainative.framework.waits;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedCondition;

public final class CustomWaitConditions {
    private CustomWaitConditions() {}

    public static ExpectedCondition<Boolean> textStopsChanging(By locator, int stablePolls) {
        return new ExpectedCondition<>() {
            private String previous;
            private int unchanged;

            @Override public Boolean apply(WebDriver driver) {
                try {
                    String current = driver.findElement(locator).getText();
                    if (current.equals(previous) && !current.isBlank()) unchanged++;
                    else unchanged = 0;
                    previous = current;
                    return unchanged >= stablePolls;
                } catch (NoSuchElementException | StaleElementReferenceException e) {
                    previous = null;
                    unchanged = 0;
                    return false;
                }
            }
        };
    }
}
