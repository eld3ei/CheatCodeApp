package org.eld3ei.util;

/**
 * 记录“程序自己模拟的按键”的抑制窗口。
 * 程序用 Robot 模拟退格 / 粘贴时，全局键盘钩子同样会收到这些按键，
 * 如果不忽略，模拟出来的字符会被当成用户输入重新进入作弊码缓冲区。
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

    public static boolean isSuppressed() {
        return System.currentTimeMillis() < ignoreUntil;
    }
}