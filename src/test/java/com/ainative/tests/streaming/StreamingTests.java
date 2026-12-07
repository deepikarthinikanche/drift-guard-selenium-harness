package com.ainative.tests.streaming;

import com.ainative.framework.streaming.StreamValidator;
import org.testng.Assert;
import org.testng.annotations.Test;

public class StreamingTests {
    @Test
    public void nonBlankContentIsRecognized() {
        Assert.assertTrue(new StreamValidator().hasVisibleContent("Hello"));
    }
}
