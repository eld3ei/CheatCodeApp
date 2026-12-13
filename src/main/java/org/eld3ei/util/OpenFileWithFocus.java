package org.eld3ei.util;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.win32.W32APIOptions;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 打开文件：已打开则把对应窗口切到前台，否则用系统默认程序打开。
 */
public final class OpenFileWithFocus {

    private static final Logger LOG = Logger.getLogger(OpenFileWithFocus.class.getName());

    private OpenFileWithFocus() {
    }

    public static void openFile(String filePath) {
        String fileName = new File(filePath).getName();
        WinDef.HWND hWnd = WindowUtils.findWindowByTitle(fileName);
        if (hWnd != null) {
            WindowUtils.focusWindow(hWnd);
            LOG.info("文件已打开，切换焦点: " + fileName);
            return;
        }
        openWithDefaultProgram(filePath);
    }

    private static void openWithDefaultProgram(String filePath) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(new File(filePath));
            } else {
                new ProcessBuilder("rundll32.exe", "url.dll,FileProtocolHandler", filePath).start();
            }
            LOG.info("已打开文件: " + filePath);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "打开文件失败: " + filePath, e);
            throw new IllegalStateException("打开文件失败：" + filePath, e);
        }
    }

    /** 基于 JNA 的窗口查找/置前。 */
    public static final class WindowUtils {

        private WindowUtils() {
        }

        public interface User32Ext extends User32 {
            User32Ext INSTANCE = Native.load("user32", User32Ext.class, W32APIOptions.DEFAULT_OPTIONS);

            boolean IsWindowVisible(WinDef.HWND hWnd);

            void GetWindowTextW(WinDef.HWND hWnd, char[] lpString, int nMaxCount);

            boolean SetForegroundWindow(WinDef.HWND hWnd);
        }

        public static WinDef.HWND findWindowByTitle(String title) {
            final WinDef.HWND[] result = {null};
            try {
                User32Ext.INSTANCE.EnumWindows((hWnd, arg) -> {
                    char[] buffer = new char[1024];
                    User32Ext.INSTANCE.GetWindowTextW(hWnd, buffer, 1024);
                    String windowTitle = Native.toString(buffer);
                    if (windowTitle != null && !windowTitle.isEmpty()
                            && windowTitle.contains(title)
                            && User32Ext.INSTANCE.IsWindowVisible(hWnd)) {
                        result[0] = hWnd;
                        return false;
                    }
                    return true;
                }, null);
            } catch (RuntimeException e) {
                LOG.log(Level.FINE, "枚举窗口失败", e);
            }
            return result[0];
        }

        public static void focusWindow(WinDef.HWND hWnd) {
            User32Ext.INSTANCE.SetForegroundWindow(hWnd);
        }
    }
}