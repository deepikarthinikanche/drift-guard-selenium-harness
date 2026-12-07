package com.ainative.framework.reporting;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class TestLogger {
    private TestLogger() {}
    public static Logger get(Class<?> type) { return LogManager.getLogger(type); }
}
