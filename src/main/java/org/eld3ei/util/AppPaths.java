package org.eld3ei.util;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 应用数据目录解析。
 * 打包成 exe 后工作目录不可预期，所有可写数据统一放到用户目录下。
 */
public final class AppPaths {

    private static final String APP_DIR_NAME = "CheatCodeApp";

    private AppPaths() {
    }

    public static Path appDataDir() {
        String appData = System.getenv("APPDATA");
        Path base;
        if (appData != null && !appData.isBlank()) {
            base = Paths.get(appData);
        } else {
            // 非 Windows 或环境变量缺失时的兜底
            base = Paths.get(System.getProperty("user.home"), ".local", "share");
        }
        return base.resolve(APP_DIR_NAME);
    }
}