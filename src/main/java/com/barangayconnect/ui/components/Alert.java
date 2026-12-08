package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Inline alert of the design system: a softly tinted rounded box with an icon and a message,
 * used for information banners, warnings (for example the emergency hotline notice) and
 * "needs attention" summaries.
 */
public class Alert extends JPanel {

    private final Color color;
    private final WrappingLabel text = new WrappingLabel("");

    public Alert(String html, Color color, Icons.Type icon) {
        super(new BorderLayout(10, 0));
        this.color = color;
        setOpaque(false);
        setName("bc.alert");
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JLabel iconLabel = new JLabel(Icons.get(icon == null ? Icons.Type.INFO : icon, 18, color));
        iconLabel.setVerticalAlignment(SwingConstants.TOP);
        add(iconLabel, BorderLayout.WEST);
        text.setFont(Theme.FONT);
        text.setForeground(Theme.mix(color, Theme.GRAY_900, 0.55));
        add(text, BorderLayout.CENTER);
        setText(html);
    }

    /** Sets the message (HTML allowed); long text wraps. */
    public void setText(String html) {
        text.setText(html);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Theme.tint(color, 0.09));
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS * 2, Theme.RADIUS * 2);
        g2.setColor(Theme.tint(color, 0.35));
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS * 2, Theme.RADIUS * 2);
        g2.dispose();
    }
}
