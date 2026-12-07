package com.ainative.framework.streaming;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.FluentWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Map;

public class StreamingObserver {
    private static final Logger log = LoggerFactory.getLogger(StreamingObserver.class);

    public record StreamMetrics(
            double uiPerceivedTtftMs,
            double maxInterTokenGapMs,
            int tokenChunkCount,
            double totalStreamDurationMs,
            boolean completedCleanly,
            String finalText
    ) {}

    public void installObserver(WebDriver driver, String containerSelector) {
        String script = """
                window.__aiStreamTelemetry = {
                    startTime: performance.now(),
                    firstTokenTime: null,
                    lastMutationTime: null,
                    maxInterTokenGapMs: 0.0,
                    tokenChunkCount: 0
                };
                const target = document.querySelector(arguments[0]) || document.body;
                if (window.__aiMutationObserver) {
                    window.__aiMutationObserver.disconnect();
                }
                window.__aiMutationObserver = new MutationObserver(() => {
                    const bubbles = document.querySelectorAll('[data-testid="assistant-message"]');
                    const latest = bubbles[bubbles.length - 1];
                    if (latest && latest.textContent && latest.textContent.trim().length > 0) {
                        const now = performance.now();
                        const t = window.__aiStreamTelemetry;
                        if (t.firstTokenTime === null) {
                            t.firstTokenTime = now;
                            t.tokenChunkCount = 1;
                        } else {
                            if (t.lastMutationTime !== null) {
                                const gap = now - t.lastMutationTime;
                                if (gap > t.maxInterTokenGapMs) {
                                    t.maxInterTokenGapMs = gap;
                                }
                            }
                            t.tokenChunkCount += 1;
                        }
                        t.lastMutationTime = now;
                    }
                });
                window.__aiMutationObserver.observe(target, {
                    childList: true,
                    subtree: true,
                    characterData: true
                });
                """;
        ((JavascriptExecutor) driver).executeScript(script, containerSelector);
    }

    public StreamMetrics awaitCompletion(WebDriver driver, Duration timeout, Duration idleQuiescence) {
        long wallStart = System.nanoTime();

        FluentWait<WebDriver> wait = new FluentWait<>(driver)
                .withTimeout(timeout)
                .pollingEvery(Duration.ofMillis(50))
                .ignoring(NoSuchElementException.class);

        wait.until(d -> {
            List<WebElement> bubbles = d.findElements(By.cssSelector("[data-testid='assistant-message']"));
            if (bubbles.isEmpty()) return false;
            WebElement latest = bubbles.get(bubbles.size() - 1);
            String completeFlag = latest.getDomAttribute("data-stream-complete");
            if ("true".equalsIgnoreCase(completeFlag)) {
                return true;
            }
            Object idleMsObj = ((JavascriptExecutor) d).executeScript(
                    "const t = window.__aiStreamTelemetry; return (t && t.lastMutationTime) ? (performance.now() - t.lastMutationTime) : -1;"
            );
            double idleMs = idleMsObj instanceof Number n ? n.doubleValue() : -1.0;
            return idleMs >= idleQuiescence.toMillis();
        });

        @SuppressWarnings("unchecked")
        Map<String, Object> telemetry = (Map<String, Object>) ((JavascriptExecutor) driver).executeScript(
                "if (window.__aiMutationObserver) window.__aiMutationObserver.disconnect();" +
                        "const t = window.__aiStreamTelemetry || {};" +
                        "const bubbles = document.querySelectorAll('[data-testid=\"assistant-message\"]');" +
                        "const latest = bubbles[bubbles.length - 1];" +
                        "return {" +
                        "  ttft: (t.firstTokenTime && t.startTime) ? (t.firstTokenTime - t.startTime) : -1," +
                        "  maxGap: (typeof t.maxInterTokenGapMs === 'number') ? t.maxInterTokenGapMs : 0," +
                        "  chunks: (typeof t.tokenChunkCount === 'number') ? t.tokenChunkCount : 0," +
                        "  complete: latest ? (latest.dataset.streamComplete === 'true') : false," +
                        "  text: latest ? latest.textContent : ''" +
                        "};"
        );

        double ttftMs = telemetry.get("ttft") instanceof Number n ? Math.round(n.doubleValue() * 100.0) / 100.0 : -1.0;
        double maxGapMs = telemetry.get("maxGap") instanceof Number n ? Math.round(n.doubleValue() * 100.0) / 100.0 : 0.0;
        int tokenChunkCount = telemetry.get("chunks") instanceof Number n ? n.intValue() : 0;
        boolean completedCleanly = Boolean.TRUE.equals(telemetry.get("complete"));
        String finalText = String.valueOf(telemetry.get("text")).trim();
        double totalDurationMs = Math.round(((System.nanoTime() - wallStart) / 1_000_000.0) * 100.0) / 100.0;

        log.info("Stream telemetry -> UI-TTFT={} ms | MaxGap={} ms | Chunks={} | Total={} ms | CleanComplete={} | Length={} chars",
                ttftMs, maxGapMs, tokenChunkCount, totalDurationMs, completedCleanly, finalText.length());

        return new StreamMetrics(ttftMs, maxGapMs, tokenChunkCount, totalDurationMs, completedCleanly, finalText);
    }
}