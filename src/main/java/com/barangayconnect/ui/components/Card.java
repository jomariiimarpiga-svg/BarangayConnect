package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/**
 * The basic surface of the design system: a white panel with rounded corners, a hairline
 * border and a soft shadow. The shadow is painted inside the panel's insets, so cards can be
 * placed in any layout without overlapping their neighbours.
 */
public class Card extends JPanel {

    private Color surface = Theme.SURFACE;
    private Color borderColor = Theme.BORDER;
    private Color accent;
    private boolean shadow = true;
    private boolean hover;
    private final int radius;

    /** A card with a BorderLayout and the given inner padding. */
    public Card(int padding) {
        this(new BorderLayout(Theme.SMALL_GAP, Theme.SMALL_GAP), padding, Theme.RADIUS_LG);
    }

    public Card(LayoutManager layout, int padding, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
        setPadding(padding);
    }

    /** Changes the inner padding (the shadow space is added automatically). */
    public final void setPadding(int padding) {
        setPadding(padding, padding, padding, padding);
    }

    public final void setPadding(int top, int left, int bottom, int right) {
        int s = Theme.SHADOW;
        setBorder(BorderFactory.createEmptyBorder(top + 1, left + s, bottom + s + 1, right + s));
    }

    /** Background color of the card (white by default). */
    public Card surface(Color color) {
        this.surface = color;
        repaint();
        return this;
    }

    public Card border(Color color) {
        this.borderColor = color;
        repaint();
        return this;
    }

    /** A colored line along the top edge (used for emphasis, for example emergency cards). */
    public Card accent(Color color) {
        this.accent = color;
        repaint();
        return this;
    }

    public Card flat() {
        this.shadow = false;
        repaint();
        return this;
    }

    /** Highlights the card while the mouse is over it (for clickable cards). */
    public void setHover(boolean hover) {
        this.hover = hover;
        repaint();
    }

    public Color getSurfaceColor() {
        return surface;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int s = Theme.SHADOW;
        int w = getWidth() - s * 2;
        int h = getHeight() - s - 2;
        int x = s;
        int y = 1;
        int arc = radius * 2;
        if (shadow) {
            // Soft shadow: a few translucent layers below and around the card.
            int layers = hover ? 5 : 3;
            for (int i = layers; i >= 1; i--) {
                g2.setColor(Theme.shadow(hover ? 7 : 6));
                g2.fillRoundRect(x - i + 1, y + i, w + (i - 1) * 2, h + 1, arc + i * 2, arc + i * 2);
            }
        }
        g2.setColor(surface);
        g2.fillRoundRect(x, y, w, h, arc, arc);
        if (accent != null) {
            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(x, y, w, h, arc, arc));
            g2.setColor(accent);
            g2.fillRect(x, y, w, 4);
            g2.setClip(null);
        }
        g2.setColor(hover ? Theme.BORDER_STRONG : borderColor);
        g2.drawRoundRect(x, y, w - 1, h - 1, arc, arc);
        if (isFocusOwner()) {
            g2.setColor(Theme.tint(Theme.PRIMARY, 0.72));
            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.drawRoundRect(x + 1, y + 1, w - 3, h - 3, arc, arc);
        }
        g2.dispose();
    }
}
