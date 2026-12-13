package org.eld3ei.entity;

import java.util.ArrayDeque;

public class FixedSizeCharQueue {
    private final int maxSize;
    private final ArrayDeque<Character> queue;

    public FixedSizeCharQueue(int maxSize) {
        this.maxSize = maxSize;
        this.queue = new ArrayDeque<>(maxSize);
    }

    public void offer(char c) {
        if (queue.size() >= maxSize) {
            queue.pollFirst(); // 移除最早的字符
        }
        queue.offer(c);
    }

    public void clear() {
        queue.clear();
    }

    public String toString() {
        StringBuilder sb = new StringBuilder(queue.size());
        for (char c : queue) {
            sb.append(c);
        }
        return sb.toString();
    }

    public String substring(int beginIndex) {
        return substring(beginIndex, length());
    }

    public String substring(int beginIndex, int endIndex) {
        return toString().substring(beginIndex, endIndex);
    }

    public int length() {
        return queue.size();
    }

}