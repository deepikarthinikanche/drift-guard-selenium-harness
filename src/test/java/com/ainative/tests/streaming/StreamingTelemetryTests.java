package com.ainative.tests.streaming;

import com.ainative.framework.config.ConfigReader;
import com.ainative.framework.driver.DriverManager;
import com.ainative.framework.streaming.StreamingObserver;
import com.ainative.tests.base.BaseTest;
import io.qameta.allure.Allure;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StreamingTelemetryTests extends BaseTest {

    @Test(priority = 1)
    public void verifyUiPerceivedTtftP95SlaOverTenRuns() {
        WebDriver driver = DriverManager.getDriver();
        String baseUrl = ConfigReader.get("baseUrl");
        double slaP95Ms = Double.parseDouble(
                ConfigReader.get("ttftP95SlaMs") == null ? "500.0" : ConfigReader.get("ttftP95SlaMs")
        );
        double maxJitterSlaMs = Double.parseDouble(
                ConfigReader.get("maxInterTokenGapMs") == null ? "350.0" : ConfigReader.get("maxInterTokenGapMs")
        );

        StreamingObserver observer = new StreamingObserver();
        List<Double> ttftSamples = new ArrayList<>();
        double peakInterTokenGapMs = 0.0;
        int minChunkCount = Integer.MAX_VALUE;

        for (int run = 1; run <= 10; run++) {
            driver.get(baseUrl);
            WebElement input = driver.findElement(By.cssSelector("[data-testid='chat-input']"));
            WebElement sendBtn = driver.findElement(By.cssSelector("[data-testid='send-button']"));

            input.sendKeys("Explain eventual consistency run " + run);
            observer.installObserver(driver, "#messages");
            sendBtn.click();

            StreamingObserver.StreamMetrics metrics = observer.awaitCompletion(
                    driver, Duration.ofSeconds(10), Duration.ofMillis(600)
            );

            Assert.assertTrue(metrics.completedCleanly(), "Run " + run + " did not receive [DONE] sentinel");
            Assert.assertTrue(metrics.uiPerceivedTtftMs() > 0,
                    "Run " + run + " recorded invalid TTFT: " + metrics.uiPerceivedTtftMs());
            Assert.assertTrue(metrics.tokenChunkCount() >= 2,
                    "Run " + run + " expected at least 2 streamed chunks, got: " + metrics.tokenChunkCount());
            Assert.assertTrue(metrics.maxInterTokenGapMs() <= maxJitterSlaMs,
                    String.format("Run %d inter-token gap %.2f ms exceeded jitter budget %.2f ms",
                            run, metrics.maxInterTokenGapMs(), maxJitterSlaMs));

            ttftSamples.add(metrics.uiPerceivedTtftMs());
            peakInterTokenGapMs = Math.max(peakInterTokenGapMs, metrics.maxInterTokenGapMs());
            minChunkCount = Math.min(minChunkCount, metrics.tokenChunkCount());
        }

        Collections.sort(ttftSamples);
        double min = ttftSamples.get(0);
        double p50 = ttftSamples.get(4);
        double p95 = ttftSamples.get((int) Math.ceil(0.95 * ttftSamples.size()) - 1);
        double max = ttftSamples.get(ttftSamples.size() - 1);

        String reportJson = String.format(
                "{\"runs\":10,\"minTtftMs\":%.2f,\"p50TtftMs\":%.2f,\"p95TtftMs\":%.2f,\"maxTtftMs\":%.2f,\"slaP95Ms\":%.2f,\"peakInterTokenGapMs\":%.2f,\"maxJitterSlaMs\":%.2f,\"minChunkCount\":%d,\"samples\":%s}",
                min, p50, p95, max, slaP95Ms, peakInterTokenGapMs, maxJitterSlaMs, minChunkCount, ttftSamples
        );
        Allure.addAttachment("UI-Perceived TTFT & Jitter 10-Run Distribution", "application/json",
                new ByteArrayInputStream(reportJson.getBytes(StandardCharsets.UTF_8)), ".json");

        System.out.printf("[STREAMING SLA] 10-Run UI-TTFT -> min=%.2f ms | p50=%.2f ms | p95=%.2f ms | max=%.2f ms (SLA <= %.2f ms) | peakGap=%.2f ms%n",
                min, p50, p95, max, slaP95Ms, peakInterTokenGapMs);

        Assert.assertTrue(p95 <= slaP95Ms,
                String.format("UI-perceived TTFT p95 (%.2f ms) breached SLA threshold (%.2f ms)", p95, slaP95Ms));
    }

    @Test(priority = 2)
    public void verifyTruncatedStreamDetectedBeforeDoneSentinel() {
        WebDriver driver = DriverManager.getDriver();
        driver.get(ConfigReader.get("baseUrl"));

        StreamingObserver observer = new StreamingObserver();
        WebElement input = driver.findElement(By.cssSelector("[data-testid='chat-input']"));
        WebElement sendBtn = driver.findElement(By.cssSelector("[data-testid='send-button']"));

        input.sendKeys("Simulate premature disconnect [TRUNCATE]");
        observer.installObserver(driver, "#messages");
        sendBtn.click();

        StreamingObserver.StreamMetrics metrics = observer.awaitCompletion(
                driver, Duration.ofSeconds(10), Duration.ofMillis(500)
        );

        Assert.assertFalse(metrics.completedCleanly(),
                "Expected truncated stream to be flagged as incomplete (missing [DONE] sentinel)");
        Assert.assertFalse(metrics.finalText().isBlank(),
                "Expected partial tokens to be captured before stream truncation");
    }

    @Test(priority = 3)
    public void verifyMidStreamStallDetected() {
        WebDriver driver = DriverManager.getDriver();
        driver.get(ConfigReader.get("baseUrl"));

        StreamingObserver observer = new StreamingObserver();
        WebElement input = driver.findElement(By.cssSelector("[data-testid='chat-input']"));
        WebElement sendBtn = driver.findElement(By.cssSelector("[data-testid='send-button']"));

        input.sendKeys("Verify mid-stream pause [SIMULATE_STALL]");
        observer.installObserver(driver, "#messages");
        sendBtn.click();

        StreamingObserver.StreamMetrics metrics = observer.awaitCompletion(
                driver, Duration.ofSeconds(10), Duration.ofMillis(1000)
        );

        Assert.assertTrue(metrics.completedCleanly(), "Expected stalled stream to finish cleanly after pause");
        Assert.assertTrue(metrics.uiPerceivedTtftMs() <= 500.0,
                "Expected initial TTFT <= 500 ms before stall, got: " + metrics.uiPerceivedTtftMs());
        Assert.assertTrue(metrics.maxInterTokenGapMs() >= 500.0,
                "Expected mid-stream gap >= 500 ms for [SIMULATE_STALL], got: " + metrics.maxInterTokenGapMs());
    }
}