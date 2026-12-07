package com.ainative.framework.selfhealing;

import com.ainative.framework.config.ConfigReader;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

public class SelfHealingEngine {
    private static final Logger log = LoggerFactory.getLogger(SelfHealingEngine.class);

    private final WebDriver driver;
    private final LocatorRepository repository;
    private final OllamaLocatorRepairer ollamaRepairer;
    private final HealedLocatorCache cache;

    public SelfHealingEngine(WebDriver driver, LocatorRepository repository) {
        this.driver = driver;
        this.repository = repository;
        this.ollamaRepairer = new OllamaLocatorRepairer();
        this.cache = new HealedLocatorCache();
    }

    public RecoveryResult recover(String key) {
        HealingMetricsTracker.recordAttempt();
        long startNanos = System.nanoTime();

        List<LocatorStrategy> strategies = repository.getAlternatives(key);
        String originalLocator = strategies.isEmpty() ? key : strategies.get(0).locator().toString();
        String currentUrl = driver.getCurrentUrl();
        double minThreshold = getConfidenceThreshold();

        byte[] beforeScreenshot = HealingAllureReporter.captureScreenshot(driver);

        // Tier 1: Persistent JSON Cache Lookup
        Optional<HealedLocatorCache.CacheEntry> cached = cache.lookup(currentUrl, originalLocator);
        if (cached.isPresent()) {
            HealedLocatorCache.CacheEntry entry = cached.get();
            if (entry.confidence() >= minThreshold) {
                List<WebElement> matches = driver.findElements(By.cssSelector(entry.healedLocator()));
                if (matches.size() == 1 && matches.get(0).isDisplayed() && matches.get(0).isEnabled()) {
                    long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
                    cache.recordSuccess(currentUrl, originalLocator, entry.healedLocator(), entry.confidence());
                    HealingMetricsTracker.recordSuccess(elapsedMs, true);

                    String desc = String.format("Cache hit CSS='%s' (confidence=%.2f, hits=%d)",
                            entry.healedLocator(), entry.confidence(), entry.successCount() + 1);
                    log.info("[Cache Heal] '{}' -> {}", key, desc);

                    HealingAllureReporter.attachHealEvent(driver, key, originalLocator, entry.healedLocator(),
                            entry.confidence(), elapsedMs, "CACHE", beforeScreenshot, matches.get(0));
                    return new RecoveryResult(true, desc, matches.get(0));
                }
            }
            // Cached selector no longer uniquely matches; invalidate and fall through
            cache.invalidate(currentUrl, originalLocator);
        }

        // Tier 2: Deterministic Repository Fallbacks
        for (LocatorStrategy strategy : strategies) {
            List<WebElement> matches = driver.findElements(strategy.locator());
            if (matches.size() == 1 && matches.get(0).isDisplayed() && matches.get(0).isEnabled()) {
                long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
                double fallbackConfidence = 0.90;
                HealingMetricsTracker.recordSuccess(elapsedMs, false);

                log.info("[Stage 1 Heal] Recovered '{}' via {}", key, strategy.description());
                HealingAllureReporter.attachHealEvent(driver, key, originalLocator, strategy.locator().toString(),
                        fallbackConfidence, elapsedMs, "REPOSITORY_FALLBACK", beforeScreenshot, matches.get(0));
                return new RecoveryResult(true, strategy.description(), matches.get(0));
            }
        }

        // Tier 3: Local Ollama LLM Repair (capped at 2 retries inside OllamaLocatorRepairer)
        if (isAiEnabled()) {
            log.info("[Stage 1 Missed] Escalating '{}' to Stage 2 Ollama", key);
            OllamaLocatorRepairer.RepairOutcome aiOutcome = ollamaRepairer.suggestAndValidate(driver, key, strategies);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

            if (aiOutcome.success()) {
                cache.recordSuccess(currentUrl, originalLocator, aiOutcome.cssSelector(), aiOutcome.confidence());
                HealingMetricsTracker.recordSuccess(elapsedMs, false);

                String desc = "Ollama " + aiOutcome.reason();
                log.info("[Stage 2 Heal] {}", desc);
                HealingAllureReporter.attachHealEvent(driver, key, originalLocator, aiOutcome.cssSelector(),
                        aiOutcome.confidence(), elapsedMs, "OLLAMA_LLM", beforeScreenshot, aiOutcome.element());
                return new RecoveryResult(true, desc, aiOutcome.element());
            }

            log.warn("[Stage 2 Rejected] '{}': {}", key, aiOutcome.reason());
            return new RecoveryResult(false, aiOutcome.reason(), null);
        }

        log.warn("Recovery failed for '{}': No unique visible and enabled alternative found", key);
        return new RecoveryResult(false, "No unique visible and enabled alternative found", null);
    }

    private double getConfidenceThreshold() {
        String raw = ConfigReader.get("selfHealingThreshold");
        if (raw == null || raw.isBlank()) return 0.65;
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return 0.65;
        }
    }

    private boolean isAiEnabled() {
        String sysProp = System.getProperty("aiEnabled");
        if (sysProp != null) {
            return Boolean.parseBoolean(sysProp);
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                return Boolean.parseBoolean(props.getProperty("aiEnabled", "false"));
            }
        } catch (Exception e) {
            log.warn("Unable to read config.properties: {}", e.getMessage());
        }
        return false;
    }
}