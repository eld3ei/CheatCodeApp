package org.eld3ei.util;

import java.awt.AWTException;
import java.awt.Robot;

/**
 * 全局共享的 {@link Robot}。
 * <p>作弊动作统一在单线程上串行执行，共享实例无需额外加锁；
 * 不要在多个线程里并发使用。</p>
 */
public final class RobotUtils {

    private static volatile Robot instance;

    private RobotUtils() {
    }

    public static Robot get() {
        Robot robot = instance;
        if (robot == null) {
            synchronized (RobotUtils.class) {
                robot = instance;
                if (robot == null) {
                    try {
                        robot = new Robot();
                    } catch (AWTException e) {
                        throw new IllegalStateException("创建 Robot 失败", e);
                    }
                    instance = robot;
                }
            }
        }
        return robot;
    }
}
