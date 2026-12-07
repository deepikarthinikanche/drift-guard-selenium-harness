package com.ainative.tests.security;

import com.ainative.framework.security.SecurityPayloads;
import org.testng.Assert;
import org.testng.annotations.Test;

public class XSSTests {
    @Test
    public void securityPayloadCatalogIsAvailable() {
        Assert.assertFalse(SecurityPayloads.xssSamples().isEmpty());
    }
}
