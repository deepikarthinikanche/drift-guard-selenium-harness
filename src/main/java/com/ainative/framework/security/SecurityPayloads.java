package com.ainative.framework.security;

import java.util.List;

public final class SecurityPayloads {
    private SecurityPayloads() {}
    public static List<String> xssSamples() {
        return List.of("<script>alert(1)</script>", "<img src=x onerror=alert(1)>");
    }
}
