package com.ainative.framework.selfhealing;

import com.ainative.framework.config.ConfigReader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class OllamaLocatorRepairer {
    private static final Logger log = LoggerFactory.getLogger(OllamaLocatorRepairer.class);
    private static final int MAX_RETRIES = 2;
    private static final Pattern HTML_OPEN_TAG = Pattern.compile("^<([a-zA-Z0-9-]+)([^>]*)>");
    private static final Pattern HTML_ATTR = Pattern.compile("([a-zA-Z0-9_-]+)=\"([^\"]*)\"");

    public record RepairOutcome(
            boolean success,
            String cssSelector,
            double confidence,
            String reason,
            WebElement element
    ) {}

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    public RepairOutcome suggestAndValidate(WebDriver driver, String locatorKey, List<LocatorStrategy> failedStrategies) {
        String selectorFilter = locatorKey.toLowerCase().contains("button")
                ? "button, [role='button'], input[type='submit']"
                : locatorKey.toLowerCase().contains("input")
                ? "textarea, input:not([type='hidden']):not([type='submit']), [contenteditable='true']"
                : "button, input, textarea, select, a, section, article, [role], [aria-label], [data-testid]";

        String domScript = """
                return Array.from(document.querySelectorAll("%s"))
                    .map(el => {
                        const clone = el.cloneNode(false);
                        clone.removeAttribute('data-expected-target');
                        clone.textContent = (el.textContent || '').trim().slice(0, 40);
                        return clone.outerHTML;
                    }).join('\\n').slice(0, 4000);
                """.formatted(selectorFilter);

        String prunedDom = (String) ((JavascriptExecutor) driver).executeScript(domScript);
        if (prunedDom == null || prunedDom.isBlank()) {
            return new RepairOutcome(false, "", 0.0, "Empty DOM at URL: " + driver.getCurrentUrl(), null);
        }

        String failedSummary = failedStrategies.stream()
                .map(s -> s.description() + " (" + s.locator() + ")")
                .collect(Collectors.joining(", "));

        String semanticGoal = describeLocatorIntent(locatorKey);

        String basePrompt = """
                You are a Selenium CSS selector generator.
                Target key: %s
                Target purpose: %s
                Previously failed locators (DO NOT output these): %s

                Rules:
                1. Inspect ALL lines in the HTML below and pick the single element whose aria-label, title, name, placeholder, or text best matches the Target purpose (ignore username/login or lookalike decoys).
                2. Copy the tag and attribute from the SAME HTML line (e.g., textarea[aria-label="Prompt Input Box"] or button[title="Transmit Prompt"]).
                3. Output ONLY ONE valid CSS selector string (no HTML tags, no markdown, no explanation).

                HTML:
                %s
                """.formatted(locatorKey, semanticGoal, failedSummary, prunedDom);

        try {
            String ollamaUrl = getOrDefault("ollamaUrl", "http://localhost:11434");
            String ollamaModel = getOrDefault("ollamaModel", "qwen2.5-coder:1.5b");
            double minThreshold = Double.parseDouble(getOrDefault("selfHealingThreshold", "0.65"));

            String prompt = basePrompt;
            String lastCss = "";
            int lastMatchCount = 0;

            for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
                lastCss = queryOllamaForCss(ollamaUrl, ollamaModel, prompt, locatorKey);
                List<WebElement> matches = safeFindElements(driver, lastCss);

                if (matches.isEmpty() && lastCss.indexOf('[') > 0) {
                    String taglessCss = lastCss.substring(lastCss.indexOf('['));
                    List<WebElement> taglessMatches = safeFindElements(driver, taglessCss);
                    if (taglessMatches.size() == 1) {
                        lastCss = taglessCss;
                        matches = taglessMatches;
                    }
                }

                lastMatchCount = matches.size();

                if (matches.size() == 1 && matches.get(0).isDisplayed() && matches.get(0).isEnabled()) {
                    WebElement candidate = matches.get(0);
                    if (!isSemanticallyCompatible(locatorKey, candidate)) {
                        String msg = "Rejected mismatched tag <" + candidate.getTagName() + "> for key '" + locatorKey + "'";
                        log.warn(msg);
                        return new RepairOutcome(false, lastCss, 0.0, msg, null);
                    }

                    double confidence = computeConfidence(lastCss, candidate);
                    if (confidence < minThreshold) {
                        String msg = String.format("Confidence %.2f below threshold %.2f for selector '%s'",
                                confidence, minThreshold, lastCss);
                        log.warn(msg);
                        return new RepairOutcome(false, lastCss, confidence, msg, null);
                    }

                    return new RepairOutcome(true, lastCss, confidence,
                            String.format("LLM repaired CSS='%s' (confidence=%.2f)", lastCss, confidence), candidate);
                }

                if (attempt < MAX_RETRIES) {
                    log.debug("Attempt {}/{} matched {} elements for '{}'; retrying with feedback",
                            attempt, MAX_RETRIES, matches.size(), locatorKey);
                    prompt = basePrompt + "\nERROR: '" + lastCss + "' matched 0 elements because that tag does not have that id/attribute. "
                            + "Do NOT use #username. Pick a different HTML line above and use its exact tag and [aria-label=\"...\"] or [name=\"...\"] attribute.";
                }
            }

            String failReason = String.format("Rejected after %d attempts: selector '%s' matched %d elements (expected exactly 1)",
                    MAX_RETRIES, lastCss, lastMatchCount);
            log.warn(failReason);
            return new RepairOutcome(false, lastCss, 0.0, failReason, null);
        } catch (Exception e) {
            log.error("Ollama recovery error for '{}': {}", locatorKey, e.getMessage());
            return new RepairOutcome(false, "", 0.0, "Ollama recovery error: " + e.getMessage(), null);
        }
    }

    private String describeLocatorIntent(String locatorKey) {
        return switch (locatorKey) {
            case "sendButton" -> "Submit or dispatch the user chat message/prompt (not feedback or login)";
            case "chatInput" -> "Compose or enter the user chat prompt/message (not username or search)";
            case "response" -> "Display the AI assistant reply or streamed response output";
            case "modelSelect" -> "Select the LLM model";
            case "stopButton" -> "Stop or abort AI response generation";
            case "regenerateButton" -> "Regenerate or retry the AI answer";
            case "copyResponseButton" -> "Copy the assistant reply";
            case "clearHistoryButton" -> "Clear the chat conversation history (not browser cache)";
            case "exportChatButton" -> "Export the chat conversation transcript (not system logs)";
            default -> locatorKey;
        };
    }

    private String getOrDefault(String key, String fallback) {
        String val = ConfigReader.get(key);
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    private String queryOllamaForCss(String ollamaUrl, String ollamaModel, String prompt, String locatorKey) throws Exception {
        String requestBody = mapper.writeValueAsString(Map.of(
                "model", ollamaModel,
                "prompt", prompt,
                "stream", false,
                "options", Map.of("temperature", 0.0)
        ));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ollamaUrl + "/api/generate"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(25))
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode root = mapper.readTree(response.body());
        String rawLine = root.path("response").asText().trim()
                .replaceAll("```[a-zA-Z]*", "")
                .replaceAll("```", "")
                .lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .findFirst()
                .orElse("");

        String normalized = normalizeToCssSelector(rawLine);
        log.debug("Ollama suggestion for '{}': raw='{}' -> normalized='{}'", locatorKey, rawLine, normalized);
        return normalized;
    }

    private List<WebElement> safeFindElements(WebDriver driver, String css) {
        if (css == null || css.isBlank()) return List.of();
        try {
            return driver.findElements(By.cssSelector(css));
        } catch (Exception e) {
            return List.of();
        }
    }

    private String normalizeToCssSelector(String raw) {
        if (!raw.startsWith("<")) {
            return raw.replaceAll("^['\"]|['\"]$", "");
        }
        Matcher tagMatcher = HTML_OPEN_TAG.matcher(raw);
        if (!tagMatcher.find()) return raw;

        String tag = tagMatcher.group(1).toLowerCase();
        String attrs = tagMatcher.group(2);
        StringBuilder css = new StringBuilder(tag);
        Matcher attrMatcher = HTML_ATTR.matcher(attrs);
        while (attrMatcher.find()) {
            String attrName = attrMatcher.group(1);
            String attrVal = attrMatcher.group(2);
            if (!attrName.equalsIgnoreCase("onclick") && !attrName.equalsIgnoreCase("style")) {
                css.append("[").append(attrName).append("=\"").append(attrVal).append("\"]");
            }
        }
        return css.toString();
    }

    private boolean isSemanticallyCompatible(String key, WebElement el) {
        String lowerKey = key.toLowerCase();
        String tag = el.getTagName().toLowerCase();
        String role = String.valueOf(el.getDomAttribute("role")).toLowerCase();

        if (lowerKey.contains("button")) {
            return tag.equals("button") || role.equals("button") || tag.equals("input");
        }
        if (lowerKey.contains("input")) {
            return tag.equals("textarea") || tag.equals("input") || "true".equals(el.getDomAttribute("contenteditable"));
        }
        return true;
    }

    private double computeConfidence(String css, WebElement el) {
        double score = 0.50;
        if (css.contains("#") || css.contains("data-testid") || css.contains("aria-label") || css.contains("name=")) {
            score += 0.30;
        } else if (css.contains("[") || css.contains(".")) {
            score += 0.15;
        }
        String text = el.getText();
        if ((text != null && !text.isBlank()) || el.getDomAttribute("placeholder") != null) {
            score += 0.15;
        }
        return Math.min(1.0, Math.round(score * 100.0) / 100.0);
    }
}