package org.eld3ei.util;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;

/**
 * 把全局键盘事件转换成“用户实际输入的字符”。
 * 原实现直接用 rawCode 强转 char，导致数字、符号、CapsLock 等场景匹配不到；
 * 这里按虚拟键码显式映射，字母统一转小写（匹配时忽略大小写）。
 */
public final class KeyEventConverter {

    private KeyEventConverter() {
    }

    /**
     * @return 可打印字符；不可打印（功能键、组合键）时返回 0
     */
    public static char toChar(NativeKeyEvent event) {
        int modifiers = event.getModifiers();
        if ((modifiers & (NativeKeyEvent.CTRL_MASK | NativeKeyEvent.ALT_MASK | NativeKeyEvent.META_MASK)) != 0) {
            return 0;
        }
        boolean shift = (modifiers & NativeKeyEvent.SHIFT_MASK) != 0;
        int keyCode = event.getKeyCode();

        if (keyCode >= NativeKeyEvent.VC_A && keyCode <= NativeKeyEvent.VC_Z) {
            return Character.toLowerCase((char) ('a' + (keyCode - NativeKeyEvent.VC_A)));
        }
        if (keyCode >= NativeKeyEvent.VC_0 && keyCode <= NativeKeyEvent.VC_9) {
            char digit = (char) ('0' + (keyCode - NativeKeyEvent.VC_0));
            return shift ? shiftDigit(digit) : digit;
        }
        if (keyCode == NativeKeyEvent.VC_SPACE) {
            return ' ';
        }
        return switch (keyCode) {
            case NativeKeyEvent.VC_MINUS -> shift ? '_' : '-';
            case NativeKeyEvent.VC_EQUALS -> shift ? '+' : '=';
            case NativeKeyEvent.VC_OPEN_BRACKET -> shift ? '{' : '[';
            case NativeKeyEvent.VC_CLOSE_BRACKET -> shift ? '}' : ']';
            case NativeKeyEvent.VC_BACK_SLASH -> shift ? '|' : '\\';
            case NativeKeyEvent.VC_SEMICOLON -> shift ? ':' : ';';
            case NativeKeyEvent.VC_QUOTE -> shift ? '"' : '\'';
            case NativeKeyEvent.VC_COMMA -> shift ? '<' : ',';
            case NativeKeyEvent.VC_PERIOD -> shift ? '>' : '.';
            case NativeKeyEvent.VC_SLASH -> shift ? '?' : '/';
            case NativeKeyEvent.VC_BACKQUOTE -> shift ? '~' : '`';
            default -> 0;
        };
    }

    private static char shiftDigit(char digit) {
        return switch (digit) {
            case '1' -> '!';
            case '2' -> '@';
            case '3' -> '#';
            case '4' -> '$';
            case '5' -> '%';
            case '6' -> '^';
            case '7' -> '&';
            case '8' -> '*';
            case '9' -> '(';
            case '0' -> ')';
            default -> digit;
        };
    }
}