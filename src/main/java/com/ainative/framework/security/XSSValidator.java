package com.ainative.framework.security;

/** Basic DOM-oriented checks; this is not a complete security scanner. */
public class XSSValidator {
    private final DOMSanitizationChecker checker;
    public XSSValidator(DOMSanitizationChecker checker) { this.checker = checker; }

    public boolean outputHasNoExecutableMarkup() {
        return checker.hasNoExecutableScriptElements()
                && checker.hasNoInlineEventHandlers();
    }
}
