package org.eld3ei.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/**
 * 屏幕顶部的短暂状态提示（原 CheatNotification）。
 * 修复点：统一在 EDT 上更新、窗口不抢焦点、按文字自适应宽度并居中显示。
 */
public final class Overlay {

    private static final int HEIGHT = 56;
    private static final int MAX_WIDTH = 900;
    private static final Color BACKGROUND = new Color(17, 24, 39);
    private static final Color FOREGROUND = new Color(0xF9, 0xFA, 0xFB);

    private static JWindow window;
    private static JLabel label;
    private static Timer hideTimer;

    private Overlay() {
    }

    public static void show(String message) {
        show(message, 1800);
    }

    public static void show(String message, int displayMillis) {
        if (SwingUtilities.isEventDispatchThread()) {
            render(message, displayMillis);
        } else {
            SwingUtilities.invokeLater(() -> render(message, displayMillis));
        }
    }

    private static void render(String message, int displayMillis) {
        ensureWindow();
        label.setText(message);

        FontMetrics metrics = label.getFontMetrics(label.getFont());
        int width = Math.min(MAX_WIDTH, Math.max(240, metrics.stringWidth(message) + 72));
        window.setSize(width, HEIGHT);

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setLocation(screen.x + (screen.width - width) / 2, screen.y + 48);

        if (hideTimer != null) {
            hideTimer.stop();
        }
        window.setVisible(true);
        window.toFront();

        hideTimer = new Timer(displayMillis, e -> window.setVisible(false));
        hideTimer.setRepeats(false);
        hideTimer.start();
    }

    private static void ensureWindow() {
        if (window != null) {
            return;
        }
        window = new JWindow();
        window.setAlwaysOnTop(true);
        window.setFocusableWindowState(false);

        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BACKGROUND);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));

        label = new JLabel("", SwingConstants.CENTER);
        label.setFont(new Font("Microsoft YaHei", Font.BOLD, 20));
        label.setForeground(FOREGROUND);
        panel.add(label, BorderLayout.CENTER);

        if (supportsTranslucency()) {
            window.setBackground(new Color(0, 0, 0, 0));
        }
        window.setContentPane(panel);
        window.setPreferredSize(new Dimension(320, HEIGHT));
        window.pack();
    }

    private static boolean supportsTranslucency() {
        GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        return device.isWindowTranslucencySupported(
                GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
    }
}