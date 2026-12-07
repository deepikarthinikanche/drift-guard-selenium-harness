package com.ainative.tests.ui;

import com.ainative.framework.config.ConfigReader;
import com.ainative.framework.driver.DriverManager;
import com.ainative.framework.pages.ChatPage;
import com.ainative.tests.base.BaseTest;
import org.testng.Assert;
import org.testng.annotations.Test;

public class ChatUITests extends BaseTest {
    @Test
    public void chatbotPageCanBeOpened() {
        String url = ConfigReader.get("baseUrl");
        Assert.assertNotNull(url, "Set baseUrl in config.properties");
        new ChatPage().open(url);
        String currentUrl = DriverManager.getDriver().getCurrentUrl();
        Assert.assertTrue(currentUrl.startsWith(ConfigReader.get("baseUrl")),
                "Unexpected URL: " + currentUrl);
    }
}
