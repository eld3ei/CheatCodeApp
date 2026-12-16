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

        // Native key codes follow keyboard positions, not alphabetical/ASCII order.
        char letter = switch (keyCode) {
            case NativeKeyEvent.VC_A -> 'a';
            case NativeKeyEvent.VC_B -> 'b';
            case NativeKeyEvent.VC_C -> 'c';
            case NativeKeyEvent.VC_D -> 'd';
            case NativeKeyEvent.VC_E -> 'e';
            case NativeKeyEvent.VC_F -> 'f';
            case NativeKeyEvent.VC_G -> 'g';
            case NativeKeyEvent.VC_H -> 'h';
            case NativeKeyEvent.VC_I -> 'i';
            case NativeKeyEvent.VC_J -> 'j';
            case NativeKeyEvent.VC_K -> 'k';
            case NativeKeyEvent.VC_L -> 'l';
            case NativeKeyEvent.VC_M -> 'm';
            case NativeKeyEvent.VC_N -> 'n';
            case NativeKeyEvent.VC_O -> 'o';
            case NativeKeyEvent.VC_P -> 'p';
            case NativeKeyEvent.VC_Q -> 'q';
            case NativeKeyEvent.VC_R -> 'r';
            case NativeKeyEvent.VC_S -> 's';
            case NativeKeyEvent.VC_T -> 't';
            case NativeKeyEvent.VC_U -> 'u';
            case NativeKeyEvent.VC_V -> 'v';
            case NativeKeyEvent.VC_W -> 'w';
            case NativeKeyEvent.VC_X -> 'x';
            case NativeKeyEvent.VC_Y -> 'y';
            case NativeKeyEvent.VC_Z -> 'z';
            default -> 0;
        };
        if (letter != 0) {
            return letter;
        }
        char digit = switch (keyCode) {
            case NativeKeyEvent.VC_0 -> '0';
            case NativeKeyEvent.VC_1 -> '1';
            case NativeKeyEvent.VC_2 -> '2';
            case NativeKeyEvent.VC_3 -> '3';
            case NativeKeyEvent.VC_4 -> '4';
            case NativeKeyEvent.VC_5 -> '5';
            case NativeKeyEvent.VC_6 -> '6';
            case NativeKeyEvent.VC_7 -> '7';
            case NativeKeyEvent.VC_8 -> '8';
            case NativeKeyEvent.VC_9 -> '9';
            default -> 0;
        };
        if (digit != 0) {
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
