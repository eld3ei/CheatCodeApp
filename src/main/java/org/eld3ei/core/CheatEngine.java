package org.eld3ei.core;

import org.eld3ei.config.CheatRule;
import org.eld3ei.entity.FixedSizeCharQueue;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 作弊模式状态机 + 触发码匹配。
 * <p>
 * 只被全局键盘钩子线程访问，规则表通过 volatile 整体替换，因此不需要额外加锁。
 */
public final class CheatEngine {

    /** 触发码最大长度，与配置校验保持一致。 */
    public static final int MAX_CODE_LENGTH = CheatRule.MAX_CODE_LENGTH;

    public record Match(CheatRule rule, int typedLength) {
    }

    private final FixedSizeCharQueue buffer = new FixedSizeCharQueue(MAX_CODE_LENGTH);

    private volatile Map<String, CheatRule> rules = Map.of();
    private volatile int longestCode = 1;

    private boolean active;
    private long lastInputTime;

    public boolean isActive() {
        return active;
    }

    public synchronized void setRules(Collection<CheatRule> newRules) {
        Map<String, CheatRule> map = new HashMap<>();
        int longest = 1;
        for (CheatRule rule : newRules) {
            map.put(rule.actionKey(), rule);
            longest = Math.max(longest, Math.min(rule.code().length(), MAX_CODE_LENGTH));
        }
        rules = map;
        longestCode = longest;
        buffer.clear();
    }

    public int ruleCount() {
        return rules.size();
    }

    public synchronized void activate() {
        active = true;
        buffer.clear();
        lastInputTime = System.currentTimeMillis();
    }

    public synchronized void deactivate() {
        active = false;
        buffer.clear();
    }

    public long idleMillis(long now) {
        return now - lastInputTime;
    }

    /**
     * 记录一个字符并尝试匹配。
     * 从最长可能匹配开始回溯，避免短触发码抢先命中长触发码。
     */
    public synchronized Match feed(char typed) {
        if (!active) {
            return null;
        }
        lastInputTime = System.currentTimeMillis();
        buffer.offer(Character.toLowerCase(typed));

        int maxLength = Math.min(buffer.length(), longestCode);
        for (int length = maxLength; length >= 1; length--) {
            String candidate = buffer.substring(buffer.length() - length);
            CheatRule rule = rules.get(candidate.toLowerCase(Locale.ROOT));
            if (rule != null) {
                return new Match(rule, length);
            }
        }
        return null;
    }
}