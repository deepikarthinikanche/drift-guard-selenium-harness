package com.ainative.framework.selfhealing;

import com.ainative.framework.config.ConfigReader;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class HealingMetricsTracker {
    private static final Logger log = LoggerFactory.getLogger(HealingMetricsTracker.class);
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private static final AtomicInteger ATTEMPTS = new AtomicInteger(0);
    private static final AtomicInteger SUCCESSES = new AtomicInteger(0);
    private static final AtomicInteger WRONG_HEALS = new AtomicInteger(0);
    private static final AtomicInteger CACHE_HITS = new AtomicInteger(0);
    private static final AtomicLong TOTAL_HEAL_TIME_MS = new AtomicLong(0);

    private HealingMetricsTracker() {}

    public static void recordAttempt() {
        ATTEMPTS.incrementAndGet();
    }

    public static void recordSuccess(long healTimeMs, boolean fromCache) {
        SUCCESSES.incrementAndGet();
        TOTAL_HEAL_TIME_MS.addAndGet(Math.max(0, healTimeMs));
        if (fromCache) {
            CACHE_HITS.incrementAndGet();
        }
    }

    public static void recordWrongHeal() {
        WRONG_HEALS.incrementAndGet();
    }

    public static void writeReport() {
        int attempts = ATTEMPTS.get();
        int successes = SUCCESSES.get();
        int wrongHeals = WRONG_HEALS.get();
        int cacheHits = CACHE_HITS.get();
        long totalMs = TOTAL_HEAL_TIME_MS.get();

        double avgHealTimeMs = (successes == 0) ? 0.0 : Math.round((totalMs * 100.0) / successes) / 100.0;
        double recoveryRate = (attempts == 0) ? 0.0 : Math.round((successes * 10000.0) / attempts) / 100.0;
        double wrongHealRate = (successes == 0) ? 0.0 : Math.round((wrongHeals * 10000.0) / successes) / 100.0;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("generatedAt", Instant.now().toString());
        payload.put("attempts", attempts);
        payload.put("successes", successes);
        payload.put("wrongHeals", wrongHeals);
        payload.put("cacheHits", cacheHits);
        payload.put("averageHealTimeMs", avgHealTimeMs);
        payload.put("recoveryRatePercent", recoveryRate);
        payload.put("wrongHealRatePercent", wrongHealRate);

        String path = ConfigReader.get("metricsOutputPath");
        File outFile = new File((path == null || path.isBlank()) ? "target/metrics.json" : path);
        try {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            MAPPER.writeValue(outFile, payload);
            log.info("Wrote self-healing metrics to {}: {}", outFile.getPath(), payload);
        } catch (Exception e) {
            log.error("Failed to write metrics.json: {}", e.getMessage());
        }
    }
}