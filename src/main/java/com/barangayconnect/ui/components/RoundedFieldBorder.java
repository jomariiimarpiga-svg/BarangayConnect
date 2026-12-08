package com.barangayconnect.ui.components;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.UIResource;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Input border of the design system: rounded corners, a light grey line, a blue focus ring
 * while the field has the keyboard focus and a red line when the field is marked invalid
 * with {@link #setError(JComponent, boolean)} (form validation feedback).
 *
 * <p>Works for text fields, combo boxes and scroll panes around text areas.</p>
 */
public class RoundedFieldBorder extends AbstractBorder implements UIResource {

    /** Client property that marks a field as invalid. */
    public static final String ERROR_KEY = "bc.fieldError";

    private final int radius;
    private final Insets padding;

    public RoundedFieldBorder(int radius, int top, int left, int bottom, int right) {
        this.radius = radius;
        this.padding = new Insets(top, left, bottom, right);
    }

    /** Marks a field as invalid (red border) or valid again. */
    public static void setError(JComponent field, boolean error) {
        field.putClientProperty(ERROR_KEY, error ? Boolean.TRUE : null);
        field.repaint();
    }

    @Override
    public Insets getBorderInsets(Component c) {
        return getBorderInsets(c, new Insets(0, 0, 0, 0));
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
        insets.top = padding.top + 2;
        insets.left = padding.left + 2;
        insets.bottom = padding.bottom + 2;
        insets.right = padding.right + 2;
        return insets;
    }

    @Override
    public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D inner = new RoundRectangle2D.Double(x + 1, y + 1, width - 3, height - 3, radius * 2, radius * 2);

        // Corners outside the rounded shape take the color of the surface behind the field.
        Area corners = new Area(new Rectangle2D.Double(x, y, width, height));
        corners.subtract(new Area(new RoundRectangle2D.Double(x + 1, y + 1, width - 2, height - 2, radius * 2, radius * 2)));
        g2.setColor(surfaceBehind(c));
        g2.fill(corners);

        boolean focused = isFocused(c);
        boolean error = c instanceof JComponent jc && Boolean.TRUE.equals(jc.getClientProperty(ERROR_KEY));
        Color line = error ? Theme.DANGER : focused ? Theme.PRIMARY : c.isEnabled() ? Theme.BORDER_STRONG : Theme.GRAY_200;
        if (focused || error) {
            // Soft outer glow (2 pixels) around the field.
            g2.setColor(Theme.alpha(error ? Theme.DANGER : Theme.PRIMARY, 45));
            g2.setStroke(new BasicStroke(3f));
            g2.draw(new RoundRectangle2D.Double(x + 1.5, y + 1.5, width - 4, height - 4, radius * 2, radius * 2));
        }
        g2.setColor(line);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(inner);
        g2.dispose();
    }

    private static boolean isFocused(Component c) {
        if (c.hasFocus()) {
            return true;
        }
        if (c instanceof JComboBox<?> combo) {
            return combo.isPopupVisible() || (combo.getEditor() != null
                    && combo.getEditor().getEditorComponent().hasFocus());
        }
        if (c instanceof JScrollPane scroll && scroll.getViewport().getView() != null) {
            return scroll.getViewport().getView().hasFocus();
        }
        return false;
    }

    /** The color of the nearest surface behind the component (a card is white, the page is grey). */
    static Color surfaceBehind(Component c) {
        Container parent = c.getParent();
        while (parent != null) {
            if (parent instanceof Card card) {
                return card.getSurfaceColor();
            }
            if (parent.isOpaque() && parent.getBackground() != null) {
                return parent.getBackground();
            }
            parent = parent.getParent();
        }
        return Theme.BACKGROUND;
    }

    /** Shape helper for components that clip their background to the field shape. */
    public Shape shape(int width, int height) {
        return new RoundRectangle2D.Double(1, 1, width - 2, height - 2, radius * 2, radius * 2);
    }
}
