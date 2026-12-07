package com.ainative.framework.pages;

import com.ainative.framework.base.BasePage;
import org.openqa.selenium.By;

public class ChatPage extends BasePage {
    private final By input = By.id("chatInput");
    private final By sendButton = By.id("sendButton");
    private final By response = By.cssSelector("[data-testid='assistant-message']");

    public void open(String url) { driver.get(url); }

    public void sendPrompt(String prompt) {
        type(input, prompt);
        click(sendButton);
    }

    public String latestResponse() {
        return visible(response).getText();
    }

    public boolean responseIsVisible() {
        return !driver.findElements(response).isEmpty()
                && driver.findElement(response).isDisplayed();
    }
}
