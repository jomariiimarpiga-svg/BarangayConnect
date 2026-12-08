package com.barangayconnect.ui.components;

import com.barangayconnect.model.ThemePreference;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Appearance setting: three selectable tiles (Light, Dark, System default) with an icon,
 * a name and a short description. The selection is applied immediately through the callback;
 * the tiles stay in step when the theme is changed elsewhere (the header toggle).
 * Keyboard: Tab to a tile, Space or Enter to choose it.
 */
public class AppearanceSelector extends JPanel {

    private final Map<ThemePreference, Tile> tiles = new EnumMap<>(ThemePreference.class);
    private final JLabel status = new JLabel();
    private final Consumer<ThemePreference> syncListener = p -> sync();

    /**
     * @param onChoose called on the Event Dispatch Thread with the chosen setting
     */
    public AppearanceSelector(Consumer<ThemePreference> onChoose) {
        super(new BorderLayout(0, 10));
        setOpaque(false);
        JPanel row = new JPanel(new GridLayout(1, 3, 12, 0));
        row.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        Icons.Type[] icons = {Icons.Type.MONITOR, Icons.Type.SUN, Icons.Type.MOON};
        for (ThemePreference preference : ThemePreference.values()) {
            Tile tile = new Tile(preference, icons[preference.ordinal()]);
            tile.addActionListener(e -> {
                if (ThemeManager.getPreference() != preference) {
                    onChoose.accept(preference);
                }
                sync();
            });
            group.add(tile);
            tiles.put(preference, tile);
            row.add(tile);
        }
        add(row, BorderLayout.CENTER);
        status.setFont(Theme.FONT_SMALL);
        status.setForeground(Theme.TEXT_SECONDARY);
        add(status, BorderLayout.SOUTH);
        ThemeManager.addListener(syncListener);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0 && !isDisplayable()) {
                ThemeManager.removeListener(syncListener);
            }
        });
        sync();
    }

    /** The tile of a setting (tests). */
    public JToggleButton tile(ThemePreference preference) {
        return tiles.get(preference);
    }

    private void sync() {
        ThemePreference current = ThemeManager.getPreference();
        tiles.forEach((preference, tile) -> tile.setSelected(preference == current));
        String active = Theme.isDark() ? "Dark" : "Light";
        status.setText(current == ThemePreference.SYSTEM
                ? "Following your device: " + active + " Mode is active. Your choice is saved to this account only."
                : active + " Mode is active. Your choice is saved to this account only.");
        repaint();
    }

    /** One choice: icon, name, description and a radio indicator. */
    private static final class Tile extends JToggleButton {
        Tile(ThemePreference preference, Icons.Type icon) {
            setName("appearance." + preference.name());
            setLayout(new BorderLayout(12, 0));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 36));
            setHorizontalAlignment(SwingConstants.LEFT);
            JLabel iconLabel = new JLabel(Icons.chip(icon, 36, Theme.PRIMARY));
            JPanel text = UiFactory.verticalBox();
            JLabel name = UiFactory.label(preference.getLabel(), Theme.FONT_BOLD, Theme.TEXT);
            JLabel description = new WrappingLabel(preference.getDescription());
            description.setFont(Theme.FONT_SMALL);
            description.setForeground(Theme.TEXT_SECONDARY);
            text.add(name);
            text.add(javax.swing.Box.createVerticalStrut(2));
            text.add(description);
            add(iconLabel, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
            getAccessibleContext().setAccessibleName(preference.getLabel() + " theme");
            getAccessibleContext().setAccessibleDescription(preference.getDescription());
            setToolTipText(preference.getDescription());
            setPreferredSize(new Dimension(220, 76));
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            boolean selected = isSelected();
            g2.setColor(selected ? Theme.tint(Theme.PRIMARY, 0.08)
                    : getModel().isRollover() ? Theme.GRAY_50 : Theme.SURFACE);
            g2.fillRoundRect(1, 1, w - 2, h - 2, 12, 12);
            if (isFocusOwner()) {
                g2.setColor(Theme.alpha(Theme.PRIMARY, 60));
                g2.setStroke(new BasicStroke(4f));
                g2.drawRoundRect(2, 2, w - 5, h - 5, 12, 12);
            }
            g2.setColor(selected ? Theme.PRIMARY : Theme.BORDER);
            g2.setStroke(new BasicStroke(selected ? 1.6f : 1f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 12, 12);
            // Radio indicator in the upper right corner.
            int r = 16;
            int x = w - r - 12;
            int y = 12;
            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(selected ? Theme.PRIMARY : Theme.BORDER_STRONG);
            g2.drawOval(x, y, r, r);
            if (selected) {
                g2.fillOval(x + 4, y + 4, r - 8, r - 8);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
