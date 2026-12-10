package com.barangayconnect.ui.components;

import com.barangayconnect.validation.InputValidator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A standard list page used by most Admin and Resident modules: optional banner, a toolbar
 * with search and filters, a paged table and buttons for the selected row.
 *
 * <p>The page loads its rows with a loader (a service call) in the background and reloads them
 * whenever it is shown again, so it always shows the current database state.</p>
 *
 * @param <T> the record type shown in the table
 */
public class ListPage<T> extends JPanel implements DashboardShell.Refreshable {

    /** First entry of every filter box. */
    public static final String ALL = "All";

    private final PagedTablePanel<T> table;
    private final JPanel north = UiFactory.verticalBox();
    private final List<Component> toolbarItems = new ArrayList<>();
    private final JPanel leftActions = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
    private final JPanel rightActions = new JPanel(new WrapLayout(FlowLayout.RIGHT, 8, 0));
    private final JButton searchButton = UiFactory.button("Search", UiFactory.ButtonStyle.SECONDARY);
    private final JLabel info = UiFactory.secondaryText(" ");
    private Callable<List<T>> loader;
    private Function<T, JComponent> cardRenderer;
    private JPanel feed;
    private java.awt.CardLayout feedCards;
    private JPanel feedCenter;
    private PagedTablePanel.EmptyState feedEmpty;
    private Consumer<T> openAction;
    private Function<List<T>, String> infoText = list -> UiFactory.plural(list.size(), list.size() + " record(s)");
    private boolean built;
    private boolean suppressFilterReload;

    public ListPage(String[] columns, Function<T, Object[]> rowMapper, int pageSize) {
        super(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        table = new PagedTablePanel<>(columns, rowMapper, pageSize);
        leftActions.setOpaque(false);
        rightActions.setOpaque(false);
        searchButton.addActionListener(e -> refresh());
        add(north, BorderLayout.NORTH);
        add(table, BorderLayout.CENTER);
        // Row actions (they need a selected row) sit under the table.
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(leftActions, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
    }

    // ------------------------------------------------------------------ building

    /** A coloured information or warning banner at the top of the page. */
    public ListPage<T> banner(String html, java.awt.Color color) {
        Icons.Type icon = color.equals(Theme.ERROR) || color.equals(Theme.WARNING) ? Icons.Type.ALERT_CIRCLE
                : Icons.Type.INFO;
        Alert alert = new Alert(html, color, icon);
        alert.setAlignmentX(LEFT_ALIGNMENT);
        north.add(alert);
        north.add(javax.swing.Box.createVerticalStrut(Theme.SPACE_MD));
        return this;
    }

    /** Adds any component (for example a highlighted action card) above the search bar. */
    public ListPage<T> header(JComponent component) {
        component.setAlignmentX(LEFT_ALIGNMENT);
        north.add(component);
        north.add(javax.swing.Box.createVerticalStrut(Theme.SPACE_MD));
        return this;
    }

    /** Adds a search field; Enter runs the search. */
    public JTextField search(String hint) {
        JTextField field = UiFactory.searchField(hint);
        field.setColumns(20);
        field.addActionListener(e -> refresh());
        toolbarItems.add(field);
        return field;
    }

    /** Adds a filter box whose first entry is "All"; changing it reloads the list. */
    public JComboBox<Object> filter(String label, Object... values) {
        Object[] items = new Object[values.length + 1];
        items[0] = ALL;
        System.arraycopy(values, 0, items, 1, values.length);
        JComboBox<Object> box = UiFactory.comboBox(items);
        box.addActionListener(e -> {
            if (built && !suppressFilterReload) {
                refresh();
            }
        });
        toolbarItems.add(UiFactory.secondaryText(label));
        toolbarItems.add(box);
        return box;
    }

    /** Adds a date field (yyyy-MM-dd) to the toolbar. */
    public JTextField dateFilter(String label) {
        JTextField field = UiFactory.dateField();
        field.addActionListener(e -> {
            if (!suppressFilterReload) {
                refresh();
            }
        });
        toolbarItems.add(UiFactory.secondaryText(label));
        toolbarItems.add(field);
        return field;
    }

    /** Adds any component to the toolbar (before the Search button). */
    public void toolbar(Component component) {
        toolbarItems.add(component);
    }

    /** A button that acts on the selected row (asks to select one first). */
    public JButton action(String text, UiFactory.ButtonStyle style, Consumer<T> onSelected) {
        JButton button = UiFactory.button(text, style);
        button.addActionListener(e -> {
            T selected = table.getSelected();
            if (selected == null) {
                UiFactory.showInfo(this, "Please select a row in the table first.");
            } else {
                onSelected.accept(selected);
            }
        });
        leftActions.add(button);
        return button;
    }

    /** A button that does not need a selection (for example "+ New"), shown at the top right. */
    public JButton command(String text, UiFactory.ButtonStyle style, Runnable action) {
        JButton button = UiFactory.button(text, style);
        button.addActionListener(e -> action.run());
        rightActions.add(button);
        return button;
    }

    /** What double-clicking a row does (usually: open the details). */
    public ListPage<T> onOpen(Consumer<T> action) {
        table.onDoubleClick(action);
        this.openAction = action;
        return this;
    }

    /**
     * Shows the records as cards instead of table rows (for example announcements and events).
     * Search, filters, loading and the empty state work the same; clicking a card runs
     * {@link #onOpen}.
     *
     * @param columns  cards per row
     * @param renderer builds the card of one record
     */
    public ListPage<T> cards(int columns, Function<T, JComponent> renderer) {
        this.cardRenderer = renderer;
        feed = new JPanel(new java.awt.GridLayout(0, columns, Theme.GAP, Theme.GAP));
        feed.setOpaque(false);
        JPanel holder = new ScrollableColumn();
        holder.add(feed, BorderLayout.NORTH);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(holder,
                javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        feedCards = new java.awt.CardLayout();
        JPanel center = new JPanel(feedCards);
        center.setOpaque(false);
        feedCenter = center;
        feedEmpty = new PagedTablePanel.EmptyState(Icons.Type.INBOX, "No records found.", null);
        Card emptyCard = new Card(16);
        emptyCard.add(feedEmpty);
        center.add(scroll, "feed");
        center.add(emptyCard, "empty");
        remove(table);
        add(center, BorderLayout.CENTER);
        return this;
    }

    /** Icon and hint of the empty state (table or cards). */
    public ListPage<T> emptyState(Icons.Type icon, String hint) {
        table.setEmptyState(icon, hint);
        if (feedEmpty != null) {
            feedEmpty.setIcon(icon);
            feedEmpty.setHint(hint);
        }
        return this;
    }

    private void showCards(List<T> list) {
        feed.removeAll();
        for (T item : list) {
            JComponent card = cardRenderer.apply(item);
            if (openAction != null) {
                UiFactory.clickable(card, null, () -> openAction.accept(item));
            }
            feed.add(card);
        }
        feedCards.show(feedCenter, list.isEmpty() ? "empty" : "feed");
        feed.revalidate();
        feed.repaint();
    }

    /** A vertical stack that always fits the width of its scroll pane. */
    private static final class ScrollableColumn extends JPanel implements javax.swing.Scrollable {
        ScrollableColumn() {
            super(new BorderLayout());
            setOpaque(false);
            // A little room so the card shadows are not cut off at the edges.
            setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 2));
        }

        @Override
        public java.awt.Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return Math.max(18, visible.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public ListPage<T> columns(int... widths) {
        table.setColumnWidths(widths);
        return this;
    }

    public ListPage<T> emptyMessage(String message) {
        table.setEmptyMessage(message);
        if (feedEmpty != null) {
            feedEmpty.setTitle(message);
        }
        return this;
    }

    public ListPage<T> infoText(Function<List<T>, String> text) {
        this.infoText = text;
        return this;
    }

    /** Sets the service call that loads the rows, finishes the layout and loads the first time. */
    public ListPage<T> load(Callable<List<T>> loader) {
        this.loader = loader;
        if (!built) {
            List<Component> items = new ArrayList<>(toolbarItems);
            if (!toolbarItems.isEmpty()) {
                items.add(searchButton);
            }
            items.add(info);
            // Top bar: search and filters on the left, page commands ("+ New ...") on the right.
            JPanel bar = new JPanel(new BorderLayout(Theme.SPACE_MD, 0));
            bar.setOpaque(false);
            JPanel filters = UiFactory.toolbar(items.toArray(new Component[0]));
            ((FlowLayout) filters.getLayout()).setHgap(Theme.SMALL_GAP);
            bar.add(filters, BorderLayout.CENTER);
            bar.add(rightActions, BorderLayout.EAST); // filled by command(), before or after load()
            bar.setAlignmentX(LEFT_ALIGNMENT);
            north.add(bar);
            built = true;
        }
        refresh();
        return this;
    }

    /** Updates a group of filter controls without issuing one load per control change. */
    public void updateFilters(Runnable update) {
        suppressFilterReload = true;
        try {
            update.run();
        } finally {
            suppressFilterReload = false;
        }
    }

    // ------------------------------------------------------------------ use

    @Override
    public void refresh() {
        if (loader == null) {
            return;
        }
        table.setLoading(true);
        UiFactory.runAsync(searchButton, loader, list -> {
            table.setData(list);
            if (cardRenderer != null) {
                showCards(list);
            }
            info.setText(infoText.apply(list));
        }, () -> table.setLoading(false));
    }

    public PagedTablePanel<T> table() {
        return table;
    }

    /** The value of a filter box, or null when "All" is selected. */
    @SuppressWarnings("unchecked")
    public static <V> V value(JComboBox<Object> box) {
        Object selected = box.getSelectedItem();
        return ALL.equals(selected) ? null : (V) selected;
    }

    /** Reads an optional date field; invalid text throws a ValidationException (shown to the user). */
    public static LocalDate date(JTextField field, String label) {
        return InputValidator.optionalDate(field.getText(), label);
    }

    /** Places a component in a padded white card (for pages that are not only a table). */
    public static JPanel card(JComponent component) {
        JPanel card = UiFactory.card(16);
        card.add(component, BorderLayout.CENTER);
        return card;
    }
}
