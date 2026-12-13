package org.eld3ei.util;

import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;

/**
 * 键盘/剪贴板相关工具。
 */
public final class CommonUtils {

    /** 文本动作中用于标记粘贴后光标位置的占位符。 */
    public static final String CARET_MARKER = "$END$";

    private CommonUtils() {
    }

    public static void copyToClipboard(String text) {
        StringSelection selection = new StringSelection(text);
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(selection, null);
    }

    /**
     * 通过剪贴板粘贴文本，支持用 {@code $END$} 指定粘贴后光标位置。
     */
    public static void inputText(String text) {
        if (text == null) {
            return;
        }
        int markerIndex = text.indexOf(CARET_MARKER);
        String payload = markerIndex >= 0
                ? text.substring(0, markerIndex) + text.substring(markerIndex + CARET_MARKER.length())
                : text;

        copyToClipboard(payload);
        pasteFromClipboard();
        if (markerIndex > 0) {
            simulateLeft(payload.length() - markerIndex);
        }
    }

    public static void pasteFromClipboard() {
        try {
            SyntheticKeys.suppress(400);
            Robot robot = new Robot();
            robot.keyPress(KeyEvent.VK_CONTROL);
            robot.keyPress(KeyEvent.VK_V);
            robot.keyRelease(KeyEvent.VK_V);
            robot.keyRelease(KeyEvent.VK_CONTROL);
        } catch (Exception e) {
            throw new IllegalStateException("模拟粘贴失败", e);
        }
    }

    public static void simulateBackspace(int times) {
        if (times <= 0) {
            return;
        }
        try {
            SyntheticKeys.suppress(times * 20L + 200L);
            Robot robot = new Robot();
            for (int i = 0; i < times; i++) {
                robot.keyPress(KeyEvent.VK_BACK_SPACE);
                robot.keyRelease(KeyEvent.VK_BACK_SPACE);
                Thread.sleep(10);
            }
        } catch (Exception e) {
            throw new IllegalStateException("模拟退格失败", e);
        }
    }

    public static void simulateLeft(int times) {
        if (times <= 0) {
            return;
        }
        try {
            SyntheticKeys.suppress(times * 10L + 100L);
            Robot robot = new Robot();
            for (int i = 0; i < times; i++) {
                robot.keyPress(KeyEvent.VK_LEFT);
                robot.keyRelease(KeyEvent.VK_LEFT);
                Thread.sleep(2);
            }
        } catch (Exception e) {
            throw new IllegalStateException("模拟方向键失败", e);
        }
    }

    public static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}