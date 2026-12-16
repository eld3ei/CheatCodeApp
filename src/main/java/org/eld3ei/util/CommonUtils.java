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

    /**
     * 粘贴后等待目标程序真正把文本插入的时间。
     * 粘贴是异步处理的，如果紧接着发方向键，目标程序可能先处理了方向键、
     * 后插入文本，光标就停在末尾而不是 {@code $END$} 处。
     */
    private static final long PASTE_SETTLE_MS = 120;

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
        sleep(2);
        pasteFromClipboard();
        if (markerIndex > 0) {
            // 等目标程序完成粘贴，再按后缀长度把光标左移到 $END$ 位置
            sleep(PASTE_SETTLE_MS);
            simulateLeft(payload.length() - markerIndex);
        }
    }

    public static void pasteFromClipboard() {
        SyntheticKeys.suppress(400);
        Robot robot = RobotUtils.get();
        robot.keyPress(KeyEvent.VK_CONTROL);
        robot.keyPress(KeyEvent.VK_V);
        robot.keyRelease(KeyEvent.VK_V);
        robot.keyRelease(KeyEvent.VK_CONTROL);
    }

    public static void simulateBackspace(int times) {
        if (times <= 0) {
            return;
        }
        SyntheticKeys.suppress(200L);
        Robot robot = RobotUtils.get();
        for (int i = 0; i < times; i++) {
            robot.keyPress(KeyEvent.VK_BACK_SPACE);
            robot.keyRelease(KeyEvent.VK_BACK_SPACE);
        }
    }

    public static void simulateLeft(int times) {
        if (times <= 0) {
            return;
        }
        SyntheticKeys.suppress(times * 6L + 150L);
        Robot robot = RobotUtils.get();
        for (int i = 0; i < times; i++) {
            robot.keyPress(KeyEvent.VK_LEFT);
            robot.keyRelease(KeyEvent.VK_LEFT);
            sleep(1);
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
