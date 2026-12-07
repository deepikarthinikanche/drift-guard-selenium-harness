package com.ainative.framework.selfhealing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.qameta.allure.Allure;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HealingAllureReporter {
    private static final Logger log = LoggerFactory.getLogger(HealingAllureReporter.class);
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private HealingAllureReporter() {}

    public static byte[] captureScreenshot(WebDriver driver) {
        try {
            if (driver instanceof TakesScreenshot ts) {
                return ts.getScreenshotAs(OutputType.BYTES);
            }
        } catch (Exception e) {
            log.debug("Screenshot capture skipped: {}", e.getMessage());
        }
        return new byte[0];
    }

    public static void attachHealEvent(
            WebDriver driver,
            String locatorKey,
            String failedLocator,
            String newLocator,
            double confidence,
            long healTimeMs,
            String source,
            byte[] beforeScreenshot,
            WebElement healedElement
    ) {
        try {
            Map<String, Object> audit = new LinkedHashMap<>();
            audit.put("locatorKey", locatorKey);
            audit.put("failedLocator", failedLocator);
            audit.put("newLocator", newLocator);
            audit.put("confidence", confidence);
            audit.put("healTimeMs", healTimeMs);
            audit.put("source", source);

            String json = MAPPER.writeValueAsString(audit);
            Allure.addAttachment("Self-Heal Audit [" + locatorKey + "]", "application/json",
                    new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), ".json");

            if (beforeScreenshot != null && beforeScreenshot.length > 0) {
                Allure.addAttachment("Before Heal [" + locatorKey + "]", "image/png",
                        new ByteArrayInputStream(beforeScreenshot), ".png");
            }

            if (healedElement != null && driver instanceof JavascriptExecutor js) {
                String previousOutline = (String) js.executeScript(
                        "const prev = arguments[0].style.outline; arguments[0].style.outline = '3px solid #22c55e'; return prev;",
                        healedElement);
                byte[] afterScreenshot = captureScreenshot(driver);
                js.executeScript("arguments[0].style.outline = arguments[1];", healedElement, previousOutline);

                if (afterScreenshot.length > 0) {
                    Allure.addAttachment("After Heal [" + locatorKey + "]", "image/png",
                            new ByteArrayInputStream(afterScreenshot), ".png");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to attach self-healing evidence to Allure: {}", e.getMessage());
        }
    }
}