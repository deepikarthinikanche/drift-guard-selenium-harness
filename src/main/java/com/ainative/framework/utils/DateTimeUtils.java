package com.ainative.framework.utils;

import java.time.Instant;

public final class DateTimeUtils {
    private DateTimeUtils() {}
    public static long nowNanos() { return System.nanoTime(); }
    public static Instant now() { return Instant.now(); }
}
