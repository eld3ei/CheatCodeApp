package org.eld3ei.util;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;

/**
 * 记录“程序自己模拟的按键”的抑制窗口。
 * 程序用 Robot 模拟退格 / 粘贴时，全局键盘钩子同样会收到这些按键，
 * 只过滤程序可能模拟的按键，避免清理触发字符时丢弃用户快速输入的字母。
 */
public final class SyntheticKeys {

    private static volatile long ignoreUntil;

    private SyntheticKeys() {
    }

    public static void suppress(long millis) {
        long until = System.currentTimeMillis() + Math.max(millis, 0L);
        if (until > ignoreUntil) {
            ignoreUntil = until;
        }
    }

    public static boolean isSuppressed(NativeKeyEvent event) {
        if (System.currentTimeMillis() >= ignoreUntil) {
            return false;
        }
        return switch (event.getKeyCode()) {
            case NativeKeyEvent.VC_BACKSPACE, NativeKeyEvent.VC_LEFT, NativeKeyEvent.VC_CONTROL -> true;
            case NativeKeyEvent.VC_V -> (event.getModifiers() & NativeKeyEvent.CTRL_MASK) != 0;
            default -> false;
        };
    }
}
