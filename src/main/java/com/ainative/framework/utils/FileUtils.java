package com.ainative.framework.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FileUtils {
    private FileUtils() {}
    public static String readString(Path path) throws IOException {
        return Files.readString(path);
    }
}
