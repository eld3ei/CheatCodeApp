package org.eld3ei.ui;

import javax.swing.JMenuItem;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 托盘菜单项：自行绘制文字。
 * 系统外观（Windows）会给菜单项预留勾选图标列与最小文字偏移，
 * 只替换图标无法完全去掉这段左侧留白，还会导致文字被挤出菜单宽度，
 * 因此这里直接接管绘制，左侧只保留固定的内边距。
 */
public class TrayMenuItem extends JMenuItem {

    private static final int PADDING_LEFT = 8;
    private static final int PADDING_RIGHT = 10;
    private static final int PADDING_TOP = 4;
    private static final int PADDING_BOTTOM = 4;

    public TrayMenuItem(String text, Runnable action) {
        super(text);
        addActionListener(e -> action.run());
        setOpaque(true);
        setBorder(null);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        return new Dimension(
                metrics.stringWidth(getText()) + PADDING_LEFT + PADDING_RIGHT,
                metrics.getHeight() + PADDING_TOP + PADDING_BOTTOM);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        boolean highlighted = isArmed() || isSelected();
        Color background = UIManager.getColor(highlighted
                ? "MenuItem.selectionBackground" : "MenuItem.background");
        if (background == null) {
            background = highlighted ? new Color(0x33, 0x99, 0xFF) : Color.WHITE;
        }
        g2.setColor(background);
        g2.fillRect(0, 0, getWidth(), getHeight());

        Color foreground = UIManager.getColor(highlighted
                ? "MenuItem.selectionForeground" : "MenuItem.foreground");
        g2.setColor(foreground == null ? Color.BLACK : foreground);

        FontMetrics metrics = g2.getFontMetrics(getFont());
        int textY = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
        g2.drawString(getText(), PADDING_LEFT, textY);
        g2.dispose();
    }
}
