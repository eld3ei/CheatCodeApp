package org.eld3ei.config;

import java.util.Locale;

/**
 * 一条作弊码规则：触发码 + 动作。
 * 配置文件中以 “触发码=动作” 的形式保存，动作支持三种写法：
 * <ul>
 *     <li>{@code 任意文本} —— 直接把文本粘贴到当前窗口（{@code $END$} 可指定光标落点）</li>
 *     <li>{@code CMD:命令} —— 执行命令行</li>
 *     <li>{@code file:路径} —— 用默认程序打开文件（已打开则切换焦点）</li>
 * </ul>
 */
public record CheatRule(String code, ActionType type, String payload) {

    /** 触发码最大长度，缓冲区与校验共用。 */
    public static final int MAX_CODE_LENGTH = 32;

    public enum ActionType {
        TEXT("输入文本"),
        CMD("执行命令"),
        FILE("打开文件");

        private final String label;

        ActionType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static final String PREFIX_CMD = "CMD:";
    private static final String PREFIX_FILE = "FILE:";
    private static final String PREFIX_TEXT = "TEXT:";

    public static CheatRule parse(String code, String rawValue) {
        String raw = rawValue == null ? "" : rawValue;
        if (raw.regionMatches(true, 0, PREFIX_CMD, 0, PREFIX_CMD.length())) {
            return new CheatRule(code, ActionType.CMD, raw.substring(PREFIX_CMD.length()).trim());
        }
        if (raw.regionMatches(true, 0, PREFIX_FILE, 0, PREFIX_FILE.length())) {
            return new CheatRule(code, ActionType.FILE, raw.substring(PREFIX_FILE.length()).trim());
        }
        if (raw.regionMatches(true, 0, PREFIX_TEXT, 0, PREFIX_TEXT.length())) {
            return new CheatRule(code, ActionType.TEXT, raw.substring(PREFIX_TEXT.length()));
        }
        return new CheatRule(code, ActionType.TEXT, raw);
    }

    /** 写回配置文件时使用的字符串形式。 */
    public String storedValue() {
        return switch (type) {
            case CMD -> PREFIX_CMD + payload;
            case FILE -> PREFIX_FILE + payload;
            case TEXT -> payload;
        };
    }

    public String actionKey() {
        return code.toLowerCase(Locale.ROOT);
    }

    /** 界面上展示的动作摘要。 */
    public String preview() {
        String text = payload.replace("\r", "").replace("\n", " ⏎ ");
        if (text.length() > 120) {
            text = text.substring(0, 120) + "…";
        }
        return text;
    }
}