package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A white button with a thin coloured outline and a small chevron, used for the
 * "Admin" and "Resident" choices on the Login Page.
 *
 * <p>Feedback is kept simple: the outline gets slightly thicker and the background
 * gets a light tint of the accent colour on hover and keyboard focus, and a
 * stronger tint while the button is pressed.</p>
 */
public class AccentOutlineButton extends JButton {

    private static final int ARC = 10;
    private final Color accent;

    /**
     * @param text   the button text
     * @param accent the outline colour (blue for Admin, green for Resident)
     */
    public AccentOutlineButton(String text, Color accent) {
        super(text);
        this.accent = accent;
        setFont(Theme.font(java.awt.Font.BOLD, 17f));
        setForeground(Theme.BRAND_INK);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Dimension size = new Dimension(190, 50);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
    }

    private Color tint(int alpha) {
        return Theme.alpha(accent, alpha);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        boolean pressed = getModel().isPressed() && getModel().isArmed();
        boolean active = getModel().isRollover();
        // Keyboard focus only thickens the outline, so the screen opens with two plain white buttons.
        float stroke = active || pressed || isFocusOwner() ? 2f : 1.5f;
        float inset = stroke / 2f + 0.5f;
        RoundRectangle2D shape = new RoundRectangle2D.Float(inset, inset,
                getWidth() - 2 * inset - 1, getHeight() - 2 * inset - 1, ARC, ARC);

        g2.setColor(Theme.SURFACE);
        g2.fill(shape);
        if (pressed) {
            g2.setColor(tint(40));
            g2.fill(shape);
        } else if (active) {
            g2.setColor(tint(16));
            g2.fill(shape);
        }
        g2.setColor(isEnabled() ? accent : Theme.BORDER);
        g2.setStroke(new BasicStroke(stroke));
        g2.draw(shape);

        // Text, centred slightly left to leave room for the chevron.
        FontMetrics fm = g2.getFontMetrics(getFont());
        g2.setFont(getFont());
        g2.setColor(isEnabled() ? getForeground() : Theme.TEXT_SECONDARY);
        int chevronSpace = 22;
        int textX = (getWidth() - chevronSpace - fm.stringWidth(getText())) / 2 + 4;
        int textY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), textX, textY);

        // Chevron ">" on the right.
        int cx = getWidth() - 28;
        int cy = getHeight() / 2;
        Path2D chevron = new Path2D.Float();
        chevron.moveTo(cx - 3, cy - 6);
        chevron.lineTo(cx + 3, cy);
        chevron.lineTo(cx - 3, cy + 6);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(chevron);
        g2.dispose();
    }
}
