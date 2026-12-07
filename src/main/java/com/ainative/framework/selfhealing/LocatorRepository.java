package com.ainative.framework.selfhealing;

import org.openqa.selenium.By;
import java.util.*;

public class LocatorRepository {
    private final Map<String, List<LocatorStrategy>> alternatives = new HashMap<>();

    public void register(String key, List<LocatorStrategy> strategies) {
        alternatives.put(key, List.copyOf(strategies));
    }

    public List<LocatorStrategy> getAlternatives(String key) {
        return alternatives.getOrDefault(key, List.of());
    }

    public static By parse(String value) {
        int separator = value.indexOf(':');
        if (separator < 1) throw new IllegalArgumentException("Expected strategy:value: " + value);
        String strategy = value.substring(0, separator).toLowerCase(Locale.ROOT);
        String selector = value.substring(separator + 1);
        return switch (strategy) {
            case "id" -> By.id(selector);
            case "name" -> By.name(selector);
            case "css" -> By.cssSelector(selector);
            case "xpath" -> By.xpath(selector);
            default -> throw new IllegalArgumentException("Unsupported locator strategy: " + strategy);
        };
    }
}
