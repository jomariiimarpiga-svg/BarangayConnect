package com.barangayconnect.ui;

import com.barangayconnect.ui.components.ResponsiveGridLayout;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dashboard grid: cards reflow to fewer columns on narrow windows instead of being squeezed. */
class ResponsiveGridLayoutTest {

    private static JPanel grid(int max, int min, int cards) {
        JPanel panel = new JPanel(new ResponsiveGridLayout(max, min, 16, 16));
        for (int i = 0; i < cards; i++) {
            JPanel card = new JPanel();
            card.setPreferredSize(new Dimension(100, 50 + i * 10));
            panel.add(card);
        }
        return panel;
    }

    @Test
    void columnsFollowTheAvailableWidth() {
        ResponsiveGridLayout layout = new ResponsiveGridLayout(5, 170, 16, 16);
        assertEquals(5, layout.columnsFor(1100, 5));
        assertEquals(4, layout.columnsFor(800, 5));
        assertEquals(1, layout.columnsFor(150, 5));
        assertEquals(2, layout.columnsFor(2000, 2), "never more columns than cards");
    }

    @Test
    void cardsFillTheWidthWithoutOverlapping() {
        JPanel panel = grid(3, 300, 3);
        panel.setSize(700, 400);
        panel.doLayout();
        Component[] cards = panel.getComponents();
        // 700 px fit two 300 px columns: the third card goes to a second row.
        assertEquals(cards[0].getY(), cards[1].getY());
        assertTrue(cards[2].getY() >= cards[0].getY() + cards[0].getHeight() + 16);
        assertEquals(700, cards[1].getX() + cards[1].getWidth(), "the row ends exactly at the right edge");
        assertTrue(cards[0].getX() + cards[0].getWidth() + 16 <= cards[1].getX(), "no overlap");
        // Cards of one row share the tallest height.
        assertEquals(cards[0].getHeight(), cards[1].getHeight());
    }

    @Test
    void preferredHeightCountsEveryRow() {
        JPanel panel = grid(2, 300, 4);
        panel.setSize(400, 10); // one column: four rows
        Dimension pref = panel.getPreferredSize();
        assertEquals(50 + 60 + 70 + 80 + 3 * 16, pref.height);
    }
}
