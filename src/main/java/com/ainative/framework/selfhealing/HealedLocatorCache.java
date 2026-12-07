package com.ainative.framework.selfhealing;

import com.ainative.framework.config.ConfigReader;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class HealedLocatorCache {
    private static final Logger log = LoggerFactory.getLogger(HealedLocatorCache.class);
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public record CacheEntry(
            String page,
            String originalLocator,
            String healedLocator,
            double confidence,
            String timestamp,
            int successCount
    ) {}

    private final File cacheFile;
    private final Map<String, CacheEntry> entries = new ConcurrentHashMap<>();

    public HealedLocatorCache() {
        String configuredPath = ConfigReader.get("healedCachePath");
        this.cacheFile = new File((configuredPath == null || configuredPath.isBlank())
                ? "target/healed-locators.json"
                : configuredPath);
        load();
    }

    public synchronized Optional<CacheEntry> lookup(String pageUrl, String originalLocator) {
        String key = buildKey(pageUrl, originalLocator);
        return Optional.ofNullable(entries.get(key));
    }

    public synchronized void recordSuccess(String pageUrl, String originalLocator, String healedLocator, double confidence) {
        String normalizedPage = normalizePage(pageUrl);
        String key = normalizedPage + "::" + originalLocator;
        CacheEntry existing = entries.get(key);
        int nextCount = (existing == null) ? 1 : existing.successCount() + 1;

        CacheEntry updated = new CacheEntry(
                normalizedPage,
                originalLocator,
                healedLocator,
                confidence,
                Instant.now().toString(),
                nextCount
        );
        entries.put(key, updated);
        persist();
    }

    public synchronized void invalidate(String pageUrl, String originalLocator) {
        String key = buildKey(pageUrl, originalLocator);
        if (entries.remove(key) != null) {
            log.info("Invalidated stale cache entry for {}", key);
            persist();
        }
    }

    private String buildKey(String pageUrl, String originalLocator) {
        return normalizePage(pageUrl) + "::" + originalLocator;
    }

    private String normalizePage(String pageUrl) {
        if (pageUrl == null || pageUrl.isBlank()) return "unknown-page";
        try {
            URI uri = URI.create(pageUrl);
            String path = (uri.getPath() == null || uri.getPath().isBlank()) ? "/" : uri.getPath();
            return uri.getHost() + path;
        } catch (Exception e) {
            return pageUrl;
        }
    }

    private void load() {
        if (!cacheFile.exists()) return;
        try {
            Map<String, CacheEntry> loaded = MAPPER.readValue(cacheFile, new TypeReference<>() {});
            entries.putAll(loaded);
            log.debug("Loaded {} healed locator entries from {}", entries.size(), cacheFile.getPath());
        } catch (Exception e) {
            log.warn("Could not load healed locator cache from {}: {}", cacheFile.getPath(), e.getMessage());
        }
    }

    private void persist() {
        try {
            File parent = cacheFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            MAPPER.writeValue(cacheFile, entries);
        } catch (Exception e) {
            log.warn("Failed to persist healed locator cache: {}", e.getMessage());
        }
    }
}