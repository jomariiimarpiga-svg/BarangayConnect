package com.barangayconnect.ui.components.laf;

import com.barangayconnect.ui.components.Theme;

import javax.swing.AbstractButton;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.plaf.UIResource;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

/** Check box and radio button indicators of the design system (rounded, primary color when on). */
public final class ToggleIcon implements Icon, UIResource {

    private static final int SIZE = 18;
    private final boolean radio;

    private ToggleIcon(boolean radio) {
        this.radio = radio;
    }

    public static Icon checkBox() {
        return new ToggleIcon(false);
    }

    public static Icon radio() {
        return new ToggleIcon(true);
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        ButtonModel model = ((AbstractButton) c).getModel();
        boolean on = model.isSelected();
        boolean enabled = model.isEnabled();
        boolean hover = model.isRollover();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.translate(x, y);
        int s = SIZE - 1;
        if (radio) {
            g2.setColor(enabled ? Theme.SURFACE : Theme.GRAY_100);
            g2.fillOval(0, 0, s, s);
            g2.setColor(!enabled ? Theme.GRAY_300 : on || hover ? Theme.PRIMARY : Theme.GRAY_300);
            g2.setStroke(new BasicStroke(on ? 1.6f : 1.2f));
            g2.drawOval(0, 0, s, s);
            if (on) {
                g2.setColor(enabled ? Theme.PRIMARY : Theme.GRAY_400);
                g2.fillOval(5, 5, s - 10, s - 10);
            }
        } else {
            g2.setColor(!enabled ? Theme.GRAY_100 : on ? Theme.PRIMARY : Theme.SURFACE);
            g2.fillRoundRect(0, 0, s, s, 6, 6);
            if (!on || !enabled) {
                g2.setColor(!enabled ? Theme.GRAY_300 : hover ? Theme.PRIMARY : Theme.GRAY_300);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, s, s, 6, 6);
            }
            if (on) {
                g2.setColor(enabled ? Theme.ON_PRIMARY : Theme.GRAY_400);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D check = new Path2D.Double();
                check.moveTo(4.5, 9);
                check.lineTo(7.5, 12);
                check.lineTo(13, 5.5);
                g2.draw(check);
            }
        }
        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
