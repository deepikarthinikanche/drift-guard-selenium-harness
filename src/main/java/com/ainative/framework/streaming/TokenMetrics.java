package com.ainative.framework.streaming;

public record TokenMetrics(long ttftMillis, long totalDurationMillis,
                           int visibleCharacterCount, boolean completed) {}
