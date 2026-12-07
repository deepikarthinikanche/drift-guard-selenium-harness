package com.ainative.tests.streaming;

import com.ainative.framework.streaming.TTFTTracker;
import org.testng.Assert;
import org.testng.annotations.Test;

public class TTFTTests {
    @Test
    public void trackerMeasuresFirstVisibleToken() throws InterruptedException {
        TTFTTracker tracker = new TTFTTracker();
        tracker.start();
        Thread.sleep(5);
        tracker.markFirstVisibleToken();
        Assert.assertTrue(tracker.getTtftMillis() >= 0);
    }
}
