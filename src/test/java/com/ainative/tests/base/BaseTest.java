package com.ainative.tests.base;

import com.ainative.framework.config.ConfigReader;
import com.ainative.framework.driver.*;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.*;

public abstract class BaseTest {
    @BeforeMethod
    public void setUp() {
        WebDriver driver = DriverFactory.createDriver();
        DriverManager.setDriver(driver);
        driver.manage().window().maximize();
    }

    protected WebDriver driver() { return DriverManager.getDriver(); }

    @AfterMethod(alwaysRun = true)
    public void tearDown() { DriverManager.quitDriver(); }
}
