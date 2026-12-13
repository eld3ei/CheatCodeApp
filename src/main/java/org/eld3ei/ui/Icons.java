package org.eld3ei.ui;

import javax.swing.ImageIcon;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;

/**
 * 图标加载。图标随 classpath 打包，避免原实现中按相对路径读取导致的空图标。
 */
public final class Icons {

    private static final String ICON_RESOURCE = "/icon/icon.png";
    private static Image baseImage;

    private Icons() {
    }

    public static Image appImage(int size) {
        Image image = loadBaseImage();
        return image.getScaledInstance(size, size, Image.SCALE_SMOOTH);
    }

    private static synchronized Image loadBaseImage() {
        if (baseImage == null) {
            URL url = Icons.class.getResource(ICON_RESOURCE);
            if (url != null) {
                baseImage = new ImageIcon(url).getImage();
            } else {
                baseImage = fallbackImage();
            }
        }
        return baseImage;
    }

    private static Image fallbackImage() {
        BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x1F, 0x29, 0x37));
        g.fillRoundRect(0, 0, 256, 256, 56, 56);
        g.setColor(new Color(0x22, 0xC5, 0x5E));
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 104));
        g.drawString("</>", 26, 154);
        g.dispose();
        return image;
    }
}