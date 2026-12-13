package org.eld3ei.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.logging.ConsoleHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * 日志初始化。打包成无控制台的 exe 后 stdout 不可见，因此统一写入文件。
 * <p>
 * 没有使用 {@link java.util.logging.FileHandler}：它依赖 .lck 锁文件，
 * 进程被强杀后会残留锁文件，导致下次启动无法写日志。这里改为每次追加写入。
 */
public final class AppLog {

    private static final String LOGGER_NAME = "org.eld3ei";
    private static final long MAX_BYTES = 2L * 1024 * 1024;

    private static boolean initialized;

    private AppLog() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT [%4$s] %2$s - %5$s%6$s%n");

        Logger root = Logger.getLogger(LOGGER_NAME);
        root.setLevel(Level.INFO);
        root.setUseParentHandlers(false);

        try {
            Path logDir = AppPaths.appDataDir().resolve("logs");
            Files.createDirectories(logDir);
            AppendingFileHandler fileHandler = new AppendingFileHandler(logDir.resolve("app.log"), MAX_BYTES);
            fileHandler.setEncoding("UTF-8");
            fileHandler.setLevel(Level.INFO);
            fileHandler.setFormatter(new SimpleFormatter());
            root.addHandler(fileHandler);
        } catch (IOException e) {
            System.err.println("日志文件初始化失败: " + e.getMessage());
        }

        ConsoleHandler console = new ConsoleHandler();
        console.setLevel(Level.INFO);
        console.setFormatter(new SimpleFormatter());
        root.addHandler(console);
    }

    /** 直接追加写入的日志处理器，避免 .lck 锁文件残留问题。 */
    private static final class AppendingFileHandler extends Handler {

        private final Path file;
        private final long maxBytes;

        private AppendingFileHandler(Path file, long maxBytes) {
            this.file = file;
            this.maxBytes = maxBytes;
        }

        @Override
        public synchronized void publish(LogRecord record) {
            if (!isLoggable(record)) {
                return;
            }
            try {
                if (Files.exists(file) && Files.size(file) > maxBytes) {
                    Files.move(file, file.resolveSibling("app.log.1"),
                            StandardCopyOption.REPLACE_EXISTING);
                }
                Files.writeString(file, getFormatter().format(record), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) {
                // 日志写入失败不应影响主流程
            }
        }

        @Override
        public void flush() {
            // 每次写入都已落盘
        }

        @Override
        public void close() {
            // 无需持有资源
        }
    }
}