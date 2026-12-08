package com.barangayconnect.ui.components.laf;

import com.barangayconnect.ui.components.Theme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/**
 * Thin scroll bar with a rounded thumb and no arrow buttons (design system).
 * Installed for every scroll bar by {@link Theme#install()}.
 */
public class ModernScrollBarUI extends BasicScrollBarUI {

    private final Color thumb;
    private final Color thumbHover;
    private final Color track;

    public ModernScrollBarUI() {
        this(Theme.GRAY_300, Theme.GRAY_400, null);
    }

    /**
     * @param thumb      thumb color
     * @param thumbHover thumb color while the mouse is over it or it is dragged
     * @param track      track color, or null for a transparent track
     */
    public ModernScrollBarUI(Color thumb, Color thumbHover, Color track) {
        this.thumb = thumb;
        this.thumbHover = thumbHover;
        this.track = track;
    }

    public static ComponentUI createUI(JComponent c) {
        return new ModernScrollBarUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        scrollbar.setOpaque(track != null);
        if (track != null) {
            scrollbar.setBackground(track);
        }
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    private static JButton zeroButton() {
        JButton button = new JButton();
        Dimension zero = new Dimension(0, 0);
        button.setPreferredSize(zero);
        button.setMinimumSize(zero);
        button.setMaximumSize(zero);
        return button;
    }

    @Override
    protected Dimension getMinimumThumbSize() {
        return new Dimension(24, 24);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle bounds) {
        if (track != null) {
            g.setColor(track);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(isDragging || isThumbRollover() ? thumbHover : thumb);
        boolean vertical = bounds.height > bounds.width;
        int inset = 2;
        int x = bounds.x + inset;
        int y = bounds.y + inset;
        int w = bounds.width - inset * 2;
        int h = bounds.height - inset * 2;
        int arc = vertical ? w : h;
        g2.fillRoundRect(x, y, w, h, arc, arc);
        g2.dispose();
    }
}
