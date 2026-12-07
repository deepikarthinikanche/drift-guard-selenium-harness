package com.ainative.framework.selfhealing;

import org.testng.IExecutionListener;

public class HealingMetricsListener implements IExecutionListener {
    @Override
    public void onExecutionFinish() {
        HealingMetricsTracker.writeReport();
    }
}