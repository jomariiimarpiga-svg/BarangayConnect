package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Small notification that slides in at the bottom right of the window, stays for a few
 * seconds and fades out: used for success feedback that needs no answer ("Saved",
 * "CMP-000801 is now Under Review."). Messages the user must read or keep (for example a
 * reference number) use a dialog instead.
 */
public final class Toast extends JPanel {

    private static final int WIDTH = 360;
    private static final int MARGIN = 24;
    private static final int VISIBLE_MS = 3600;
    private static final List<Toast> SHOWN = new ArrayList<>();

    private float opacity;
    private final JLayeredPane layer;
    private Timer timer;

    private Toast(JLayeredPane layer, String message, Dialogs.Kind kind) {
        super(new BorderLayout(12, 0));
        this.layer = layer;
        setOpaque(false);
        setName("bc.toast");
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 10));
        JLabel icon = new JLabel(Icons.chip(kind.icon, 32, kind.color));
        add(icon, BorderLayout.WEST);
        JLabel text = new JLabel("<html><div style='width:250px'>" + message.replace("&", "&amp;")
                .replace("<", "&lt;").replace("\n", "<br>") + "</div></html>");
        text.setFont(Theme.FONT);
        text.setForeground(Theme.TEXT);
        add(text, BorderLayout.CENTER);
        JButton close = new JButton(Icons.get(Icons.Type.CLOSE, 14, Theme.GRAY_400));
        close.setContentAreaFilled(false);
        close.setBorderPainted(false);
        close.setFocusable(false);
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.setToolTipText("Close");
        close.addActionListener(e -> fadeOut());
        add(close, BorderLayout.EAST);
        putClientProperty("bc.kind", kind);
        putClientProperty("bc.message", message);
    }

    /** Shows a toast in the window of {@code anchor} (or the active window). */
    public static void show(Component anchor, String message, Dialogs.Kind kind) {
        Window window = Dialogs.ownerOf(anchor);
        // A toast belongs to the main window, not to a dialog that is about to close.
        while (window instanceof javax.swing.JDialog && window.getOwner() != null) {
            window = window.getOwner();
        }
        if (!(window instanceof RootPaneContainer container) || !window.isShowing()) {
            Dialogs.message(anchor, kind, kind == Dialogs.Kind.SUCCESS ? "Done" : "BarangayConnect", message);
            return;
        }
        JLayeredPane layer = container.getLayeredPane();
        Toast toast = new Toast(layer, message, kind);
        Dimension size = toast.getPreferredSize();
        toast.setSize(WIDTH, Math.max(56, size.height));
        layer.add(toast, JLayeredPane.POPUP_LAYER);
        SHOWN.add(toast);
        layoutAll(layer);
        toast.fadeIn();
    }

    private static void layoutAll(JLayeredPane layer) {
        int y = layer.getHeight() - MARGIN;
        for (int i = SHOWN.size() - 1; i >= 0; i--) {
            Toast t = SHOWN.get(i);
            if (t.layer != layer) {
                continue;
            }
            y -= t.getHeight();
            t.setLocation(layer.getWidth() - WIDTH - MARGIN, y);
            y -= 10;
        }
        layer.repaint();
    }

    private void fadeIn() {
        timer = new Timer(15, null);
        timer.addActionListener(e -> {
            opacity = Math.min(1f, opacity + 0.12f);
            repaint();
            if (opacity >= 1f) {
                timer.stop();
                Timer stay = new Timer(VISIBLE_MS, ev -> fadeOut());
                stay.setRepeats(false);
                stay.start();
            }
        });
        timer.start();
    }

    private void fadeOut() {
        if (timer != null) {
            timer.stop();
        }
        timer = new Timer(15, null);
        timer.addActionListener(e -> {
            opacity = Math.max(0f, opacity - 0.1f);
            repaint();
            if (opacity <= 0f) {
                timer.stop();
                SHOWN.remove(this);
                layer.remove(this);
                layoutAll(layer);
            }
        });
        timer.start();
    }

    @Override
    public void paint(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
        super.paint(g2);
        g2.dispose();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        for (int i = 4; i >= 1; i--) {
            g2.setColor(Theme.shadow(10));
            g2.fillRoundRect(2 - i / 2, 2 + i, w - 4 + i, h - 4, 16, 16);
        }
        g2.setColor(Theme.SURFACE);
        g2.fillRoundRect(2, 2, w - 4, h - 6, 14, 14);
        g2.setColor(Theme.BORDER);
        g2.drawRoundRect(2, 2, w - 5, h - 7, 14, 14);
        Dialogs.Kind kind = (Dialogs.Kind) getClientProperty("bc.kind");
        g2.setColor(kind.color);
        g2.fillRoundRect(2, 2, 4, h - 6, 4, 4);
        g2.dispose();
    }
}
