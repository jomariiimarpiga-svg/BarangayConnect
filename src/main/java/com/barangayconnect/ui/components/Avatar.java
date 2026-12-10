package com.barangayconnect.ui.components;

import javax.accessibility.AccessibleRole;
import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Round profile picture: the user's photo cropped to a circle, or their initials on a
 * colored background when there is no photo.
 */
public class Avatar extends AccessibleCanvasComponent {

    private final int size;
    private final Color color;
    private String initials = "?";
    private String personName;
    private BufferedImage image;
    private boolean ring;

    public Avatar(int size, Color color) {
        this.size = size;
        this.color = color;
        setOpaque(false);
        Dimension d = new Dimension(size, size);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
        updateAccessibleMetadata();
    }

    /** Uses the first letters of the first and last word of the name. */
    public void setPerson(String name) {
        personName = name == null || name.isBlank() ? null : name.trim();
        initials = initialsOf(name);
        setToolTipText(name);
        updateAccessibleMetadata();
        repaint();
    }

    /** Shows a photo (JPG, PNG or GIF bytes); null or unreadable data shows the initials. */
    public void setPhoto(byte[] data) {
        image = null;
        if (data != null) {
            try {
                image = ImageIO.read(new ByteArrayInputStream(data));
            } catch (IOException e) {
                image = null;
            }
        }
        updateAccessibleMetadata();
        repaint();
    }

    private void updateAccessibleMetadata() {
        String name = personName == null ? "Profile picture" : "Profile picture of " + personName;
        String appearance = image == null ? "Initials shown: " + initials + "." : "A profile photo is shown.";
        setAccessibleMetadata(name, appearance);
    }

    @Override
    protected AccessibleCanvasContext createAccessibleContext() {
        return new AccessibleAvatar();
    }

    /** An avatar is exposed as an icon rather than an unlabeled painted canvas. */
    protected class AccessibleAvatar extends AccessibleCanvasContext {
        @Override
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.ICON;
        }
    }

    /** A white ring around the avatar (used on colored backgrounds). */
    public Avatar ring(boolean ring) {
        this.ring = ring;
        return this;
    }

    public static String initialsOf(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String trimmed = name.trim();
        if (trimmed.contains(",")) {
            // "Domingo, Teresa Diaz" -> first name "Teresa", last name "Domingo"
            String last = trimmed.substring(0, trimmed.indexOf(',')).trim();
            String rest = trimmed.substring(trimmed.indexOf(',') + 1).trim();
            if (!last.isEmpty() && !rest.isEmpty()) {
                return (rest.substring(0, 1) + last.substring(0, 1)).toUpperCase(Locale.ROOT);
            }
        }
        String[] words = trimmed.replace(",", " ").split("\\s+");
        String first = words[0].substring(0, 1);
        String last = words.length > 1 ? words[words.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.ROOT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;
        Ellipse2D circle = new Ellipse2D.Double(x, y, size, size);
        if (image != null) {
            // Center-crop the photo to a square, then clip it to the circle.
            int side = Math.min(image.getWidth(), image.getHeight());
            int sx = (image.getWidth() - side) / 2;
            int sy = (image.getHeight() - side) / 2;
            g2.setClip(circle);
            g2.drawImage(image, x, y, x + size, y + size, sx, sy, sx + side, sy + side, null);
            g2.setClip(null);
        } else {
            g2.setColor(Theme.tint(color, 0.16));
            g2.fill(circle);
            g2.setColor(Theme.ink(color, 0.1));
            g2.setFont(Theme.FONT_BOLD.deriveFont(Font.BOLD, Math.max(11f, size * 0.38f)));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(initials, x + (size - fm.stringWidth(initials)) / 2,
                    y + (size + fm.getAscent() - fm.getDescent()) / 2);
        }
        if (ring) {
            g2.setColor(Color.WHITE);
            g2.setStroke(new java.awt.BasicStroke(2.5f));
            g2.draw(new Ellipse2D.Double(x + 1, y + 1, size - 2, size - 2));
        }
        g2.dispose();
    }
}
