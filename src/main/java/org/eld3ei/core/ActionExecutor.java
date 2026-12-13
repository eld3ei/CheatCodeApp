package org.eld3ei.core;

import org.eld3ei.config.CheatRule;
import org.eld3ei.util.CommonUtils;
import org.eld3ei.util.OpenFileWithFocus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 执行作弊码对应的动作。
 */
public final class ActionExecutor {

    private static final Logger LOG = Logger.getLogger(ActionExecutor.class.getName());

    private ActionExecutor() {
    }

    /**
     * @return 供界面展示的执行结果
     */
    public static String execute(CheatRule rule) {
        try {
            return switch (rule.type()) {
                case TEXT -> {
                    CommonUtils.inputText(rule.payload());
                    yield "已输入文本（触发码 " + rule.code() + "）";
                }
                case FILE -> openFile(rule.payload());
                case CMD -> {
                    runCommandAsync(rule.payload());
                    yield "已执行命令：" + rule.payload();
                }
            };
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "执行动作失败: " + rule, e);
            return "执行失败：" + e.getMessage();
        }
    }

    private static String openFile(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return "文件路径为空";
        }
        Path path = Paths.get(rawPath);
        if (!Files.exists(path)) {
            LOG.warning("文件不存在: " + path);
            return "文件不存在：" + path;
        }
        OpenFileWithFocus.openFile(path.toString());
        return "已打开文件：" + path;
    }

    /**
     * 命令放到独立线程执行，避免像 notepad 这类会长时间占用的命令阻塞后续动作。
     */
    private static void runCommandAsync(String command) {
        Thread worker = new Thread(() -> {
            try {
                Process process = new ProcessBuilder("cmd.exe", "/c", command)
                        .redirectErrorStream(true)
                        .start();
                Charset outputCharset = resolveConsoleCharset();
                StringBuilder output = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), outputCharset))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (output.length() < 2000) {
                            output.append(line).append(System.lineSeparator());
                        }
                    }
                }
                int exitCode = process.waitFor();
                if (exitCode == 0) {
                    LOG.info("命令执行完成: " + command);
                } else {
                    LOG.warning("命令退出码 " + exitCode + ": " + command);
                }
                if (!output.isEmpty()) {
                    LOG.fine("命令输出: " + output.toString().trim());
                }
            } catch (IOException e) {
                LOG.log(Level.SEVERE, "命令启动失败: " + command, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "cheat-command");
        worker.setDaemon(true);
        worker.start();
    }

    private static Charset resolveConsoleCharset() {
        String name = System.getProperty("sun.jnu.encoding");
        try {
            return name == null ? Charset.defaultCharset() : Charset.forName(name);
        } catch (RuntimeException e) {
            return Charset.defaultCharset();
        }
    }
}