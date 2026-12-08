package com.barangayconnect.ui.components.laf;

import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Theme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;

/**
 * Combo box with the design system's rounded field look: white background, chevron arrow,
 * padded items and a light popup. Installed for every combo box by {@link Theme#install()}.
 */
public class ModernComboBoxUI extends BasicComboBoxUI {

    public static ComponentUI createUI(JComponent c) {
        return new ModernComboBoxUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        comboBox.setOpaque(false);
        comboBox.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    protected JButton createArrowButton() {
        JButton button = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                // Chevron only; the field border is painted by the combo box.
                Icons.get(Icons.Type.CHEVRON_DOWN, 16, comboBox.isEnabled() ? Theme.GRAY_500 : Theme.GRAY_300)
                        .paintIcon(this, g, (getWidth() - 16) / 2 - 2, (getHeight() - 16) / 2);
            }
        };
        button.setName("ComboBox.arrowButton");
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setContentAreaFilled(false);
        button.setFocusable(false);
        button.setOpaque(false);
        button.setPreferredSize(new Dimension(28, 28));
        return button;
    }

    @Override
    protected ListCellRenderer<Object> createRenderer() {
        return new ItemRenderer();
    }

    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup popup = new BasicComboPopup(comboBox);
        popup.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER_STRONG),
                BorderFactory.createEmptyBorder(4, 0, 4, 0)));
        popup.getList().setSelectionBackground(Theme.SELECTION);
        popup.getList().setSelectionForeground(Theme.TEXT);
        return popup;
    }

    @Override
    public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
        g.setColor(comboBox.isEnabled() ? Theme.SURFACE : Theme.GRAY_50);
        g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    @Override
    public void paint(Graphics g, JComponent c) {
        // Paint the inner background ourselves (the combo box is not opaque so the rounded
        // corners of its border stay clean).
        java.awt.Insets insets = c.getInsets();
        g.setColor(comboBox.isEnabled() ? Theme.SURFACE : Theme.GRAY_50);
        g.fillRect(insets.left, insets.top, c.getWidth() - insets.left - insets.right,
                c.getHeight() - insets.top - insets.bottom);
        super.paint(g, c);
    }

    @Override
    public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
        // Never paint the selected value highlighted inside the closed box.
        super.paintCurrentValue(g, bounds, false);
    }

    @Override
    public Dimension getMinimumSize(JComponent c) {
        Dimension size = super.getMinimumSize(c);
        return new Dimension(size.width, Math.max(size.height, Theme.CONTROL_HEIGHT));
    }

    /** Padded list item. */
    private static final class ItemRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                                                      boolean focused) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, false);
            label.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            label.setFont(Theme.FONT);
            if (index < 0) {
                // The value shown inside the closed combo box.
                label.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4));
                label.setOpaque(false);
                label.setForeground(list.isEnabled() ? Theme.TEXT : Theme.GRAY_400);
            } else {
                label.setBackground(selected ? Theme.SELECTION : Theme.SURFACE);
                label.setForeground(Theme.TEXT);
            }
            return label;
        }
    }
}
