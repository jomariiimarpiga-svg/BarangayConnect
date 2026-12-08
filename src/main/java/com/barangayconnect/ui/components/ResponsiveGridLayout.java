package com.barangayconnect.ui.components;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * Grid for dashboard cards that adapts to the available width: it uses as many columns as fit
 * (each column at least {@code minCellWidth} wide, at most {@code maxColumns}), gives every
 * column the same width and makes the cards of one row equally tall. When the window gets
 * narrower the cards move to the next row instead of being squeezed or clipped, so there is
 * no horizontal scrolling and no overlapping.
 */
public class ResponsiveGridLayout implements LayoutManager {

    private final int maxColumns;
    private final int minCellWidth;
    private final int hgap;
    private final int vgap;
    private int lastColumns = -1;

    public ResponsiveGridLayout(int maxColumns, int minCellWidth, int hgap, int vgap) {
        this.maxColumns = Math.max(1, maxColumns);
        this.minCellWidth = Math.max(1, minCellWidth);
        this.hgap = hgap;
        this.vgap = vgap;
    }

    /** Number of columns used for the given inner width and number of visible cards. */
    public int columnsFor(int width, int count) {
        if (count <= 0) {
            return 1;
        }
        int fit = width <= 0 ? maxColumns : (width + hgap) / (minCellWidth + hgap);
        return Math.max(1, Math.min(Math.min(maxColumns, count), fit));
    }

    private Component[] visible(Container parent) {
        return java.util.Arrays.stream(parent.getComponents()).filter(Component::isVisible).toArray(Component[]::new);
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        synchronized (parent.getTreeLock()) {
            Insets in = parent.getInsets();
            Component[] items = visible(parent);
            int width = parent.getWidth() - in.left - in.right;
            int columns = columnsFor(width, items.length);
            int height = 0;
            int widest = 0;
            for (int start = 0; start < items.length; start += columns) {
                int rowHeight = 0;
                for (int i = start; i < Math.min(items.length, start + columns); i++) {
                    Dimension d = items[i].getPreferredSize();
                    rowHeight = Math.max(rowHeight, d.height);
                    widest = Math.max(widest, d.width);
                }
                height += rowHeight + (start == 0 ? 0 : vgap);
            }
            int prefWidth = width > 0 ? width : columns * widest + (columns - 1) * hgap;
            return new Dimension(prefWidth + in.left + in.right, height + in.top + in.bottom);
        }
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        Insets in = parent.getInsets();
        Dimension pref = preferredLayoutSize(parent);
        return new Dimension(Math.min(minCellWidth, pref.width) + in.left + in.right, pref.height);
    }

    @Override
    public void layoutContainer(Container parent) {
        synchronized (parent.getTreeLock()) {
            Insets in = parent.getInsets();
            Component[] items = visible(parent);
            int width = parent.getWidth() - in.left - in.right;
            int columns = columnsFor(width, items.length);
            int cell = Math.max(0, (width - (columns - 1) * hgap) / columns);
            int y = in.top;
            for (int start = 0; start < items.length; start += columns) {
                int end = Math.min(items.length, start + columns);
                int rowHeight = 0;
                for (int i = start; i < end; i++) {
                    rowHeight = Math.max(rowHeight, items[i].getPreferredSize().height);
                }
                for (int i = start; i < end; i++) {
                    int column = i - start;
                    int x = in.left + column * (cell + hgap);
                    // The last column takes the rounding remainder, so the row ends exactly at the edge.
                    int w = column == columns - 1 ? in.left + width - x : cell;
                    items[i].setBounds(x, y, w, rowHeight);
                }
                y += rowHeight + vgap;
            }
            if (columns != lastColumns) {
                // The number of rows changed: the parents must ask again for the new height.
                boolean changed = lastColumns != -1;
                lastColumns = columns;
                if (changed) {
                    SwingUtilities.invokeLater(parent::revalidate);
                }
            }
        }
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }
}
