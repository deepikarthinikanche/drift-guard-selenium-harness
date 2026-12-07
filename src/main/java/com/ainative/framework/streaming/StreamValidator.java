package com.ainative.framework.streaming;

public class StreamValidator {
    public boolean hasVisibleContent(String text) {
        return text != null && !text.isBlank();
    }

    public boolean meetsTtftSla(long ttftMillis, long slaMillis) {
        return ttftMillis >= 0 && ttftMillis <= slaMillis;
    }
}
