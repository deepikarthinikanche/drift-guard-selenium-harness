package com.ainative.tests.selfhealing;

import com.ainative.framework.config.ConfigReader;
import com.ainative.framework.driver.DriverManager;
import com.ainative.framework.selfhealing.LocatorRepository;
import com.ainative.framework.selfhealing.RecoveryResult;
import com.ainative.framework.selfhealing.SelfHealingEngine;
import com.ainative.tests.base.BaseTest;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

public class SelfHealingTests extends BaseTest {

    private static final AtomicInteger TOTAL_SCENARIOS = new AtomicInteger(0);
    private static final AtomicInteger RECOVERED_SCENARIOS = new AtomicInteger(0);

    @BeforeClass(alwaysRun = true)
    public void resetCacheBeforeSuite() {
        clearHealCache();
    }

    private void clearHealCache() {
        try {
            String path = ConfigReader.get("healedCachePath");
            Files.deleteIfExists(Path.of((path == null || path.isBlank()) ? "target/healed-locators.json" : path));
        } catch (Exception ignored) {
        }
    }

    private RecoveryResult runRecoveryBenchmark(String locatorKey, String mutationScript) {
        WebDriver driver = DriverManager.getDriver();
        driver.get(ConfigReader.get("baseUrl"));

        if (mutationScript != null && !mutationScript.isBlank()) {
            ((JavascriptExecutor) driver).executeScript(mutationScript);
        }

        SelfHealingEngine engine = new SelfHealingEngine(driver, new LocatorRepository());
        RecoveryResult result = engine.recover(locatorKey);

        TOTAL_SCENARIOS.incrementAndGet();
        if (result.recovered()) {
            RECOVERED_SCENARIOS.incrementAndGet();
        }
        System.out.printf("[BENCHMARK] Key='%s' | Recovered=%s | Strategy=%s%n",
                locatorKey, result.recovered(), result.strategy());
        return result;
    }

    @Test(priority = 1)
    public void stage1_recoverSendButtonViaFallbackCssTypeSubmit() {
        RecoveryResult result = runRecoveryBenchmark("sendButton", "");
        Assert.assertTrue(result.recovered(), "Expected Stage 1 fallback to recover sendButton");
    }

    @Test(priority = 2)
    public void stage1_recoverChatInputViaFallbackPlaceholder() {
        RecoveryResult result = runRecoveryBenchmark("chatInput", "");
        Assert.assertTrue(result.recovered(), "Expected Stage 1 fallback to recover chatInput");
    }

    @Test(priority = 3)
    public void stage2_ollamaRecoversMutatedSendButtonWhenTypeSubmitRemoved() {
        RecoveryResult result = runRecoveryBenchmark("sendButton",
                "const btn = document.querySelector('[data-testid=\"send-button\"]');" +
                        "if (btn) { btn.removeAttribute('data-testid'); btn.removeAttribute('id'); " +
                        "btn.removeAttribute('type'); btn.setAttribute('aria-label', 'Dispatch Message'); btn.textContent = 'Dispatch'; }");

        Assert.assertTrue(result.recovered(),
                "Expected Stage 2 Ollama to recover heavily mutated sendButton: " + result.strategy());
        Assert.assertTrue(result.strategy().contains("Ollama LLM"),
                "Expected recovery via Ollama LLM, got: " + result.strategy());
    }

    @Test(priority = 4)
    public void stage2_ollamaRecoversMutatedChatInputWhenPlaceholderRemoved() {
        clearHealCache();
        RecoveryResult result = runRecoveryBenchmark("chatInput",
                "const el = document.querySelector('[data-testid=\"chat-input\"]');" +
                        "if (el) { el.removeAttribute('data-testid'); el.removeAttribute('id'); " +
                        "el.removeAttribute('name'); el.removeAttribute('placeholder'); el.setAttribute('aria-label', 'Prompt Input Box'); }");

        Assert.assertTrue(result.recovered(),
                "Expected Stage 2 Ollama to recover heavily mutated chatInput: " + result.strategy());
        Assert.assertTrue(result.strategy().contains("Ollama LLM"),
                "Expected recovery via Ollama LLM, got: " + result.strategy());
    }

    @Test(priority = 5)
    public void stage2_ollamaRecoversMutatedResponseContainer() {
        RecoveryResult result = runRecoveryBenchmark("response",
                "const msg = document.createElement('div');" +
                        "msg.setAttribute('role', 'article');" +
                        "msg.setAttribute('aria-label', 'AI Assistant Reply');" +
                        "msg.textContent = 'Streamed AI response content';" +
                        "(document.getElementById('messages') || document.body).appendChild(msg);");

        Assert.assertTrue(result.recovered(),
                "Expected Stage 2 Ollama to recover mutated response container: " + result.strategy());
    }

    @Test(priority = 6)
    public void guardrail_rejectsAmbiguousMultiElementMatch() {
        clearHealCache();
        WebDriver driver = DriverManager.getDriver();
        driver.get(ConfigReader.get("baseUrl"));

        // Hide other buttons and inject two identical buttons so any selector matches 2 visible elements
        ((JavascriptExecutor) driver).executeScript(
                "const btn = document.querySelector('[data-testid=\"send-button\"]');" +
                        "document.querySelectorAll('button').forEach(b => { if (b !== btn) b.style.display = 'none'; });" +
                        "if (btn) { btn.removeAttribute('data-testid'); btn.removeAttribute('id'); btn.removeAttribute('type'); btn.setAttribute('aria-label', 'Duplicate Action'); btn.textContent = 'Duplicate'; }" +
                        "const clone = document.createElement('button');" +
                        "clone.setAttribute('aria-label', 'Duplicate Action'); clone.textContent = 'Duplicate';" +
                        "document.body.appendChild(clone);"
        );

        SelfHealingEngine engine = new SelfHealingEngine(driver, new LocatorRepository());
        RecoveryResult result = engine.recover("sendButton");
        Assert.assertFalse(result.recovered(),
                "Expected guardrail to reject ambiguous selector matching >1 elements, but got: " + result.strategy());
    }

    @Test(priority = 7)
    public void cache_secondRunHealsFromJsonCacheWithoutLlm() {
        clearHealCache();
        String mutation = "const el = document.querySelector('[data-testid=\"chat-input\"]');" +
                "if (el) { el.removeAttribute('data-testid'); el.removeAttribute('id'); " +
                "el.removeAttribute('name'); el.removeAttribute('placeholder'); el.setAttribute('aria-label', 'Prompt Input Box'); }";

        // First call populates target/healed-locators.json; second call must hit the cache directly
        RecoveryResult firstRun = runRecoveryBenchmark("chatInput", mutation);
        Assert.assertTrue(firstRun.recovered(), "Expected initial heal to succeed: " + firstRun.strategy());

        RecoveryResult secondRun = runRecoveryBenchmark("chatInput", mutation);
        Assert.assertTrue(secondRun.recovered(), "Expected cache to recover chatInput: " + secondRun.strategy());
        Assert.assertTrue(secondRun.strategy().startsWith("Cache hit"),
                "Expected recovery from JSON cache, got: " + secondRun.strategy());
    }

    @AfterClass(alwaysRun = true)
    public void printRecoveryBenchmarkSummary() {
        int total = TOTAL_SCENARIOS.get();
        int recovered = RECOVERED_SCENARIOS.get();
        double rate = total == 0 ? 0.0 : (recovered * 100.0) / total;
        System.out.println("======================================================");
        System.out.printf("SELF-HEALING BENCHMARK SUMMARY: %d/%d (%.1f%%) RECOVERED%n", recovered, total, rate);
        System.out.println("======================================================");
    }
}