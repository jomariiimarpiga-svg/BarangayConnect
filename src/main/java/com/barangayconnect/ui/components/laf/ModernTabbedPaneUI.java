package com.barangayconnect.ui.components.laf;

import com.barangayconnect.ui.components.Theme;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/**
 * Underline tabs (design system): grey labels, the selected tab in the primary color with a
 * 2-pixel underline, a hover color and a thin line under the whole tab row.
 */
public class ModernTabbedPaneUI extends BasicTabbedPaneUI {

    public static ComponentUI createUI(JComponent c) {
        return new ModernTabbedPaneUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        tabInsets = new Insets(10, 16, 10, 16);
        selectedTabPadInsets = new Insets(0, 0, 0, 0);
        tabAreaInsets = new Insets(0, 0, 0, 0);
        contentBorderInsets = new Insets(12, 0, 0, 0);
        tabPane.setOpaque(false);
        tabPane.setFont(Theme.FONT_BOLD);
    }

    @Override
    protected void installListeners() {
        super.installListeners();
        tabPane.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                tabPane.repaint();
            }
        });
    }

    @Override
    protected int calculateTabHeight(int placement, int index, int fontHeight) {
        return fontHeight + tabInsets.top + tabInsets.bottom;
    }

    @Override
    protected void paintTabArea(Graphics g, int placement, int selectedIndex) {
        Rectangle bounds = tabPane.getBounds();
        int height = calculateTabAreaHeight(placement, runCount, maxTabHeight);
        g.setColor(Theme.BORDER);
        g.fillRect(0, height - 1, bounds.width, 1);
        super.paintTabArea(g, placement, selectedIndex);
    }

    @Override
    protected void paintTabBackground(Graphics g, int placement, int index, int x, int y, int w, int h,
                                      boolean selected) {
        if (!selected && getRolloverTab() == index) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.GRAY_100);
            g2.fillRoundRect(x + 2, y + 4, w - 4, h - 8, 8, 8);
            g2.dispose();
        }
    }

    @Override
    protected void paintTabBorder(Graphics g, int placement, int index, int x, int y, int w, int h,
                                  boolean selected) {
        if (selected) {
            g.setColor(Theme.PRIMARY);
            g.fillRect(x + 4, y + h - 2, w - 8, 2);
        }
    }

    @Override
    protected void paintText(Graphics g, int placement, Font font, FontMetrics metrics, int index, String title,
                             Rectangle textRect, boolean selected) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(font);
        Color color = !tabPane.isEnabledAt(index) ? Theme.GRAY_300
                : selected ? Theme.PRIMARY : getRolloverTab() == index ? Theme.TEXT : Theme.GRAY_500;
        g2.setColor(color);
        g2.drawString(title, textRect.x, textRect.y + metrics.getAscent());
        g2.dispose();
    }

    @Override
    protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects, int index, Rectangle iconRect,
                                       Rectangle textRect, boolean selected) {
        // The underline already shows the selected tab.
    }

    @Override
    protected void paintContentBorder(Graphics g, int placement, int selectedIndex) {
        // No box around the content: pages draw their own cards.
    }

    @Override
    protected Insets getContentBorderInsets(int placement) {
        return contentBorderInsets;
    }
}
