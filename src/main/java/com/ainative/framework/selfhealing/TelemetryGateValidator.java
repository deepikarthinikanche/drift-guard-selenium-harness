package com.ainative.framework.selfhealing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;

public class TelemetryGateValidator {
    public static void main(String[] args) throws IOException {
        File metricsFile = new File(args.length > 0 ? args[0] : "target/metrics.json");
        double minRecoveryRate = args.length > 1 ? Double.parseDouble(args[1]) : 95.0;
        double maxWrongHealRate = args.length > 2 ? Double.parseDouble(args[2]) : 0.0;

        if (!metricsFile.exists()) {
            throw new IllegalStateException("Missing healing metrics file: " + metricsFile.getPath());
        }

        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(metricsFile);
        double recoveryRate = root.path("recoveryRatePercent").asDouble(-1.0);
        double wrongHealRate = root.path("wrongHealRatePercent").asDouble(100.0);
        int attempts = root.path("attempts").asInt(0);

        if (attempts == 0) {
            throw new AssertionError("No self-healing attempts recorded in " + metricsFile.getPath());
        }
        if (recoveryRate < minRecoveryRate) {
            throw new AssertionError(String.format(
                    "Recovery rate %.2f%% is below required threshold %.2f%%", recoveryRate, minRecoveryRate));
        }
        if (wrongHealRate > maxWrongHealRate) {
            throw new AssertionError(String.format(
                    "Wrong heal rate %.2f%% exceeded maximum allowed %.2f%%", wrongHealRate, maxWrongHealRate));
        }

        System.out.printf("Telemetry gate PASSED: attempts=%d, recovery=%.2f%% (>= %.2f%%), wrongHeals=%.2f%% (<= %.2f%%)%n",
                attempts, recoveryRate, minRecoveryRate, wrongHealRate, maxWrongHealRate);
    }
}