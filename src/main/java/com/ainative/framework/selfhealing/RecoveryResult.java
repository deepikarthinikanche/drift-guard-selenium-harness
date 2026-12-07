package com.ainative.framework.selfhealing;

import org.openqa.selenium.WebElement;

public record RecoveryResult(boolean recovered, String strategy, WebElement element) {}
