package com.ainative.framework.utils;

import org.openqa.selenium.*;
import java.io.IOException;
import java.nio.file.*;

public final class ScreenshotUtils {
    private ScreenshotUtils() {}
    public static Path capture(WebDriver driver, String fileName) throws IOException {
        Path directory = Path.of("screenshots");
        Files.createDirectories(directory);
        Path target = directory.resolve(fileName + ".png");
        Files.copy(((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE).toPath(),
                target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }
}
