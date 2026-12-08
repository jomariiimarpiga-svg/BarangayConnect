package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A reusable data table of the design system: a rounded card with the table, an empty state,
 * a loading state and pagination.
 *
 * <p>The panel keeps the full list of objects and shows one page at a time
 * (for example 50 rows), so large lists such as 900 service requests stay fast
 * and readable. {@link #getSelected()} returns the object behind the selected row,
 * so screens never have to read values back out of table cells.</p>
 *
 * @param <T> the type of object shown in each row
 */
public class PagedTablePanel<T> extends Card {

    private static final String TABLE_CARD = "table";
    private static final String EMPTY_CARD = "empty";
    private static final String LOADING_CARD = "loading";

    private final Function<T, Object[]> rowMapper;
    private final int pageSize;
    private final boolean numbered;
    private final DefaultTableModel model;
    private final JTable table;
    private final JLabel summaryLabel = UiFactory.secondaryText(" ");
    private final JLabel pageLabel = UiFactory.secondaryText(" ");
    private final EmptyState empty = new EmptyState(Icons.Type.INBOX, "No records found.", null);
    private final JButton previousButton = UiFactory.secondaryButton("Previous");
    private final JButton nextButton = UiFactory.secondaryButton("Next");
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JPanel footer;
    private final Timer loadingDelay;
    private String visibleCard = TABLE_CARD;

    private List<T> items = new ArrayList<>();
    private int page;

    /**
     * @param columns   the column headers
     * @param rowMapper converts one object into the values of one table row
     * @param pageSize  rows per page
     */
    public PagedTablePanel(String[] columns, Function<T, Object[]> rowMapper, int pageSize) {
        this(columns, rowMapper, pageSize, false);
    }

    /**
     * @param columns   the column headers
     * @param rowMapper converts one object into the values of one table row
     * @param pageSize  rows per page
     * @param numbered  if true, a first "#" column shows each row's position in the whole list
     *                  (used when the order itself matters, such as the priority queue)
     */
    public PagedTablePanel(String[] columns, Function<T, Object[]> rowMapper, int pageSize, boolean numbered) {
        super(new BorderLayout(), 0, Theme.RADIUS);
        this.rowMapper = rowMapper;
        this.pageSize = pageSize;
        this.numbered = numbered;

        model = new DefaultTableModel(numbered ? withNumberColumn(columns) : columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // tables are read-only; edits happen in dialogs
            }
        };
        table = UiFactory.table(model);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.SURFACE);
        // The header sits on the card's grey band, so the card's rounded corners stay clean.
        table.getTableHeader().setOpaque(false);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.getColumnHeader().setOpaque(false);
        JPanel corner = new JPanel();
        corner.setOpaque(false);
        scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, corner);

        body.setOpaque(false);
        body.add(scroll, TABLE_CARD);
        body.add(empty, EMPTY_CARD);
        body.add(new LoadingState(), LOADING_CARD);
        add(body, BorderLayout.CENTER);
        footer = buildFooter();
        add(footer, BorderLayout.SOUTH);

        previousButton.setIcon(Icons.get(Icons.Type.CHEVRON_LEFT, 14, Theme.GRAY_600));
        previousButton.setDisabledIcon(Icons.get(Icons.Type.CHEVRON_LEFT, 14, Theme.GRAY_300));
        nextButton.setIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.GRAY_600));
        nextButton.setDisabledIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.GRAY_300));
        nextButton.setHorizontalTextPosition(SwingConstants.LEFT);
        previousButton.addActionListener(e -> showPage(page - 1));
        nextButton.addActionListener(e -> showPage(page + 1));
        loadingDelay = new Timer(180, e -> showCard(LOADING_CARD));
        loadingDelay.setRepeats(false);
        showPage(0);
    }

    private static String[] withNumberColumn(String[] columns) {
        String[] result = new String[columns.length + 1];
        result[0] = "#";
        System.arraycopy(columns, 0, result, 1, columns.length);
        return result;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (TABLE_CARD.equals(visibleCard)) {
            // Grey band behind the column headers, clipped to the card's rounded top corners.
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int s = Theme.SHADOW;
            int w = getWidth() - s * 2;
            g2.clip(new java.awt.geom.RoundRectangle2D.Double(s + 1, 2, w - 2, getHeight(), Theme.RADIUS * 2 - 2,
                    Theme.RADIUS * 2 - 2));
            g2.setColor(Theme.GRAY_50);
            g2.fillRect(s, 1, w, Theme.TABLE_HEADER_HEIGHT);
            g2.dispose();
        }
    }

    private JPanel buildFooter() {
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(8, 14, 8, 10)));
        // CENTER (not WEST) lets the summary shrink instead of overlapping the buttons in narrow cards
        summaryLabel.setMinimumSize(new java.awt.Dimension(0, 0));
        bar.add(summaryLabel, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.setOpaque(false);
        for (JButton button : new JButton[]{previousButton, nextButton}) {
            button.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        }
        buttons.add(previousButton);
        buttons.add(pageLabel);
        buttons.add(nextButton);
        bar.add(buttons, BorderLayout.EAST);
        return bar;
    }

    /**
     * Replaces the table contents and returns to the first page.
     *
     * @param newItems the objects to display, already sorted
     */
    public void setData(List<T> newItems) {
        loadingDelay.stop();
        items = new ArrayList<>(newItems);
        showPage(0);
    }

    public List<T> getData() {
        return List.copyOf(items);
    }

    /** Shows the loading state (after a short delay, so quick loads do not flicker). */
    public void setLoading(boolean loading) {
        if (loading) {
            loadingDelay.restart();
        } else {
            loadingDelay.stop();
            if (LOADING_CARD.equals(visibleCard)) {
                showCard(items.isEmpty() ? EMPTY_CARD : TABLE_CARD);
            }
        }
    }

    /** Message shown when the list is empty, for example "No complaints match your search." */
    public void setEmptyMessage(String message) {
        empty.setTitle(message);
    }

    /** Icon and hint shown with the empty message. */
    public void setEmptyState(Icons.Type icon, String hint) {
        empty.setIcon(icon);
        empty.setHint(hint);
    }

    /** Hides the pagination bar (for short lists on dashboards). */
    public void setFooterVisible(boolean visible) {
        footer.setVisible(visible);
    }

    private void showCard(String name) {
        visibleCard = name;
        cards.show(body, name);
        repaint();
    }

    private void showPage(int requestedPage) {
        int pageCount = Math.max(1, (items.size() + pageSize - 1) / pageSize);
        page = Math.max(0, Math.min(requestedPage, pageCount - 1));

        model.setRowCount(0);
        int start = page * pageSize;
        int end = Math.min(start + pageSize, items.size());
        for (int i = start; i < end; i++) {
            Object[] values = rowMapper.apply(items.get(i));
            if (numbered) {
                Object[] withNumber = new Object[values.length + 1];
                withNumber[0] = i + 1;
                System.arraycopy(values, 0, withNumber, 1, values.length);
                values = withNumber;
            }
            model.addRow(values);
        }

        showCard(items.isEmpty() ? EMPTY_CARD : TABLE_CARD);
        summaryLabel.setText(items.isEmpty() ? "0 records"
                : pageCount == 1
                ? String.format("%d record%s", items.size(), items.size() == 1 ? "" : "s")
                : String.format("Showing %d-%d of %d", start + 1, end, items.size()));
        summaryLabel.setToolTipText(summaryLabel.getText());
        pageLabel.setText(pageCount > 1 ? "Page " + (page + 1) + " of " + pageCount : "");
        pageLabel.setVisible(pageCount > 1);
        previousButton.setEnabled(page > 0);
        nextButton.setEnabled(page < pageCount - 1);
    }

    /** @return the object of the selected row, or {@code null} if nothing is selected */
    public T getSelected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : items.get(page * pageSize + row);
    }

    /** Runs an action when a row is double-clicked (usually "view details"). */
    public void onDoubleClick(Consumer<T> action) {
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && getSelected() != null) {
                    action.accept(getSelected());
                }
            }
        });
        table.setToolTipText(null);
    }

    /** Sets preferred column widths in pixels, in column order. */
    public void setColumnWidths(int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    public JTable getTable() {
        return table;
    }

    /** Empty state: icon in a tinted circle, a title and an optional hint. */
    public static final class EmptyState extends JPanel {
        private final JLabel icon = new JLabel();
        private final JLabel title = new JLabel("", SwingConstants.CENTER);
        private final JLabel hint = new JLabel("", SwingConstants.CENTER);

        public EmptyState(Icons.Type iconType, String titleText, String hintText) {
            super(new GridBagLayout());
            setOpaque(false);
            setName("bc.emptyState");
            JPanel column = UiFactory.verticalBox();
            icon.setAlignmentX(CENTER_ALIGNMENT);
            title.setAlignmentX(CENTER_ALIGNMENT);
            hint.setAlignmentX(CENTER_ALIGNMENT);
            title.setFont(Theme.FONT_SUBHEADING);
            title.setForeground(Theme.GRAY_700);
            hint.setFont(Theme.FONT_SMALL);
            hint.setForeground(Theme.GRAY_500);
            column.add(icon);
            column.add(javax.swing.Box.createVerticalStrut(10));
            column.add(title);
            column.add(javax.swing.Box.createVerticalStrut(4));
            column.add(hint);
            add(column);
            setIcon(iconType);
            setTitle(titleText);
            setHint(hintText);
        }

        public void setIcon(Icons.Type type) {
            icon.setIcon(Icons.chip(type, 52, Theme.GRAY_400, Theme.GRAY_100));
        }

        public void setTitle(String text) {
            title.setText(text);
        }

        public void setHint(String text) {
            hint.setText(text == null || text.isBlank() ? " " : text);
        }
    }

    /** Loading state: an animated spinner and "Loading...". */
    public static final class LoadingState extends JPanel {
        private final Spinner spinner = new Spinner();

        public LoadingState() {
            super(new GridBagLayout());
            setOpaque(false);
            JPanel column = UiFactory.verticalBox();
            spinner.setAlignmentX(CENTER_ALIGNMENT);
            JLabel text = UiFactory.secondaryText("Loading...");
            text.setAlignmentX(CENTER_ALIGNMENT);
            column.add(spinner);
            column.add(javax.swing.Box.createVerticalStrut(8));
            column.add(text);
            add(column);
        }
    }

    /** Small rotating arc; animates only while it is on screen. */
    public static final class Spinner extends JPanel {
        private int angle;
        private final Timer timer = new Timer(40, e -> {
            angle = (angle + 24) % 360;
            repaint();
        });

        public Spinner() {
            setOpaque(false);
            java.awt.Dimension size = new java.awt.Dimension(28, 28);
            setPreferredSize(size);
            setMaximumSize(size);
            addHierarchyListener(e -> {
                if (isShowing()) {
                    timer.start();
                } else {
                    timer.stop();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setStroke(new java.awt.BasicStroke(3f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.GRAY_200);
            g2.drawOval(3, 3, getWidth() - 7, getHeight() - 7);
            g2.setColor(Theme.PRIMARY);
            g2.drawArc(3, 3, getWidth() - 7, getHeight() - 7, -angle, 90);
            g2.dispose();
        }
    }
}
