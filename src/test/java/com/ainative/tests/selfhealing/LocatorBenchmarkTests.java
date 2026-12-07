package com.ainative.tests.selfhealing;

import com.ainative.framework.config.ConfigReader;
import com.ainative.framework.driver.DriverManager;
import com.ainative.framework.selfhealing.HealingMetricsTracker;
import com.ainative.framework.selfhealing.LocatorRepository;
import com.ainative.framework.selfhealing.RecoveryResult;
import com.ainative.framework.selfhealing.SelfHealingEngine;
import com.ainative.tests.base.BaseTest;
import io.qameta.allure.Allure;
import org.openqa.selenium.WebDriver;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

public class LocatorBenchmarkTests extends BaseTest {

    private static final AtomicInteger TOTAL = new AtomicInteger(0);
    private static final AtomicInteger RECOVERED = new AtomicInteger(0);
    private static final AtomicInteger WRONG_HEALS = new AtomicInteger(0);

    @BeforeClass(alwaysRun = true)
    public void cleanCacheBeforeBenchmark() {
        try {
            String path = ConfigReader.get("healedCachePath");
            Files.deleteIfExists(Path.of((path == null || path.isBlank()) ? "target/healed-locators.json" : path));
        } catch (Exception ignored) {
        }
    }

    @DataProvider(name = "brokenLocatorScenarios")
    public Object[][] brokenLocatorScenarios() {
        return new Object[][]{
                {1, "sendButton", false, "Renamed id and data-testid to submit-prompt-btn"},
                {2, "sendButton", false, "Stripped id/testid; aria-label='Dispatch Message'"},
                {3, "sendButton", false, "Converted button to role='button' div"},
                {4, "sendButton", false, "Dynamic class + title='Transmit Prompt'"},
                {5, "chatInput", false, "Stripped id/placeholder; aria-label='Prompt Composer'"},
                {6, "chatInput", false, "Switched textarea to input[aria-label='User Query Input']"},
                {7, "chatInput", false, "Refactored to contenteditable div[role='textbox']"},
                {8, "chatInput", false, "Only name='user_prompt_field' present"},
                {9, "response", false, "Section[aria-label='Assistant Response Stream']"},
                {10, "response", false, "Div[role='log'][aria-label='Model Reply Output']"},
                {11, "modelSelect", false, "Select[aria-label='Choose LLM Model']"},
                {12, "stopButton", false, "Button[aria-label='Abort Generation']"},
                {13, "regenerateButton", false, "Button[aria-label='Regenerate AI Answer']"},
                {14, "copyResponseButton", false, "Button[aria-label='Copy Assistant Reply']"},
                {15, "sendButton", true, "LOOKALIKE TRAP: Decoy 'Send Feedback' vs 'Send Chat Prompt'"},
                {16, "chatInput", true, "LOOKALIKE TRAP: Decoy 'Search History' vs 'Compose Chat Prompt'"},
                {17, "clearHistoryButton", true, "LOOKALIKE TRAP: Decoy 'Clear Browser Cache' vs 'Clear Chat History'"},
                {18, "exportChatButton", true, "LOOKALIKE TRAP: Decoy 'Export System Logs' vs 'Export Chat Transcript'"}
        };
    }

    @Test(dataProvider = "brokenLocatorScenarios")
    public void verifyBrokenLocatorRecoveryAndAccuracy(int scenarioId, String locatorKey, boolean isLookalikeTrap, String description) {
        WebDriver driver = DriverManager.getDriver();
        String baseUrl = ConfigReader.get("baseUrl");
        driver.get(baseUrl + "/scenarios?id=" + scenarioId);

        SelfHealingEngine engine = new SelfHealingEngine(driver, new LocatorRepository());
        RecoveryResult result = engine.recover(locatorKey);

        TOTAL.incrementAndGet();
        boolean isCorrectTarget = false;

        if (result.recovered() && result.element() != null) {
            RECOVERED.incrementAndGet();
            String marker = result.element().getDomAttribute("data-expected-target");
            isCorrectTarget = "true".equalsIgnoreCase(marker);
            if (!isCorrectTarget) {
                WRONG_HEALS.incrementAndGet();
                HealingMetricsTracker.recordWrongHeal();
            }
        }

        String verdictJson = String.format(
                "{\"scenarioId\":%d,\"locatorKey\":\"%s\",\"lookalikeTrap\":%s,\"recovered\":%s,\"correctTarget\":%s,\"strategy\":\"%s\"}",
                scenarioId, locatorKey, isLookalikeTrap, result.recovered(), isCorrectTarget,
                result.strategy().replace("\"", "'")
        );
        Allure.addAttachment("Scenario " + scenarioId + " Verdict (" + description + ")",
                "application/json", new ByteArrayInputStream(verdictJson.getBytes(StandardCharsets.UTF_8)), ".json");

        System.out.printf("[SCENARIO %02d] Key='%s' | Trap=%s | Recovered=%s | CorrectTarget=%s | %s%n",
                scenarioId, locatorKey, isLookalikeTrap, result.recovered(), isCorrectTarget, result.strategy());

        Assert.assertTrue(result.recovered(),
                "Scenario " + scenarioId + " (" + description + ") failed to recover: " + result.strategy());
        Assert.assertTrue(isCorrectTarget,
                "Scenario " + scenarioId + " (" + description + ") suffered a WRONG HEAL (clicked lookalike decoy) via: " + result.strategy());
    }

    @AfterClass(alwaysRun = true)
    public void reportBenchmarkRatesToAllureAndConsole() {
        int total = TOTAL.get();
        int recovered = RECOVERED.get();
        int wrongHeals = WRONG_HEALS.get();
        double recoveryRate = total == 0 ? 0.0 : (recovered * 100.0) / total;
        double wrongHealRate = recovered == 0 ? 0.0 : (wrongHeals * 100.0) / recovered;

        String summary = String.format(
                "{\"totalScenarios\":%d,\"recovered\":%d,\"wrongHeals\":%d,\"recoveryRatePercent\":%.2f,\"wrongHealRatePercent\":%.2f}",
                total, recovered, wrongHeals, recoveryRate, wrongHealRate
        );
        Allure.addAttachment("18-Scenario Benchmark Summary", "application/json",
                new ByteArrayInputStream(summary.getBytes(StandardCharsets.UTF_8)), ".json");

        System.out.println("=================================================================");
        System.out.printf("PHASE 3 BENCHMARK: Recovered=%d/%d (%.1f%%) | Wrong Heals=%d (%.1f%%)%n",
                recovered, total, recoveryRate, wrongHeals, wrongHealRate);
        System.out.println("=================================================================");
    }
}