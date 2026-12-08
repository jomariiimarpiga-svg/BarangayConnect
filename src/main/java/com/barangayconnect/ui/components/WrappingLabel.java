package com.barangayconnect.ui.components;

import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import java.awt.Dimension;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * An HTML label that wraps its text to the width the layout gives it and asks for the
 * matching height, so long messages never run off the edge of a card or banner.
 */
public class WrappingLabel extends JLabel {

    private int lastWidth = -1;

    public WrappingLabel(String text) {
        super(text);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (getWidth() != lastWidth) {
                    lastWidth = getWidth();
                    revalidate();
                }
            }
        });
    }

    @Override
    public void setText(String text) {
        super.setText(text == null ? "" : text.startsWith("<html>") ? text : "<html>" + text + "</html>");
    }

    @Override
    public Dimension getPreferredSize() {
        View view = (View) getClientProperty(BasicHTML.propertyKey);
        int width = getWidth();
        if (view == null || width <= 0) {
            Dimension size = super.getPreferredSize();
            return new Dimension(Math.min(size.width, 420), size.height);
        }
        int available = width - getInsets().left - getInsets().right;
        view.setSize(Math.max(available, 1), 0);
        int height = (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS));
        return new Dimension(Math.min((int) Math.ceil(view.getPreferredSpan(View.X_AXIS)), width),
                height + getInsets().top + getInsets().bottom);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(40, super.getMinimumSize().height);
    }
}
