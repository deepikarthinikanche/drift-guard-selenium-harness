package com.ainative.framework.streaming;

public class TTFTTracker {
    private long startNanos;
    private long firstVisibleTokenNanos = -1;

    public void start() {
        startNanos = System.nanoTime();
        firstVisibleTokenNanos = -1;
    }

    public void markFirstVisibleToken() {
        if (firstVisibleTokenNanos < 0) firstVisibleTokenNanos = System.nanoTime();
    }

    public long getTtftMillis() {
        if (firstVisibleTokenNanos < 0) return -1;
        return (firstVisibleTokenNanos - startNanos) / 1_000_000;
    }
}
