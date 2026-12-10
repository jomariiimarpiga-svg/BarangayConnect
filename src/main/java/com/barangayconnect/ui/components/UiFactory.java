package com.barangayconnect.ui.components;

import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.DataAccessException;
import com.barangayconnect.exception.ValidationException;

import javax.accessibility.AccessibleContext;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Factory for the reusable building blocks of the design system (buttons, inputs, cards,
 * tables, status badges, messages) and for running database work in the background with
 * {@link SwingWorker}. Every screen builds its interface from these methods, so they all
 * look and behave the same.
 */
public final class UiFactory {

    private static final Logger LOGGER = Logger.getLogger(UiFactory.class.getName());

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** Friendly date for cards and lists, for example "Dec 3, 2026". */
    public static final DateTimeFormatter DATE_LONG = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    public static final DateTimeFormatter DATE_TIME_LONG = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a",
            Locale.ENGLISH);

    /**
     * Semantic color of every status and priority label (the text shown by the enums'
     * {@code toString()}), compared without regard to case.
     */
    private static final Map<String, Color> BADGE_COLORS = new HashMap<>();

    static {
        badge(Theme.WARNING, "Pending", "Under Review", "In Review", "High", "Waiting");
        badge(Theme.PRIMARY, "Submitted", "New", "Approved", "Open", "Published", "Acknowledged", "Normal",
                "Unread", "Scheduled", "Suggestion", "Upcoming");
        badge(Theme.VIOLET, "In Progress", "Processing", "Responding");
        badge(Theme.TEAL, "Ready For Release", "Ready for Release");
        badge(Theme.SUCCESS, "Resolved", "Completed", "Claimed", "Returned", "Active", "Yes", "Done", "Today",
                "Complete");
        badge(Theme.DANGER, "Rejected", "Urgent", "No Show", "Lost", "Emergency", "Important");
        badge(Theme.GRAY_500, "Low", "Inactive", "Closed", "Cancelled", "Draft", "Unpublished", "Archived", "Read",
                "Found", "No", "Incomplete", "Past");
    }

    private static void badge(Color color, String... labels) {
        for (String label : labels) {
            BADGE_COLORS.put(label.toLowerCase(Locale.ROOT), color);
        }
    }

    /** The badge color of a status or priority label, or null if the text is not a status. */
    public static Color badgeColor(Object value) {
        return value == null ? null : BADGE_COLORS.get(value.toString().toLowerCase(Locale.ROOT));
    }

    private UiFactory() {
    }

    /**
     * Sets an accessible name when the component exposes an accessibility context.
     *
     * <p>Most Swing controls provide one. Direct {@code JComponent} subclasses do not unless
     * they create it themselves, so optional metadata must not prevent the UI from opening.</p>
     */
    public static void setAccessibleName(JComponent component, String name) {
        updateAccessibleContext(component, context -> context.setAccessibleName(name));
    }

    /** Sets an accessible description without making optional metadata a UI initialization risk. */
    public static void setAccessibleDescription(JComponent component, String description) {
        updateAccessibleContext(component, context -> context.setAccessibleDescription(description));
    }

    private static void updateAccessibleContext(JComponent component, Consumer<AccessibleContext> update) {
        if (component == null) {
            return;
        }
        try {
            AccessibleContext context = component.getAccessibleContext();
            if (context != null) {
                update.accept(context);
            }
        } catch (RuntimeException failure) {
            LOGGER.log(Level.FINE, "Could not set optional accessibility metadata on "
                    + component.getClass().getName(), failure);
        }
    }

    // ------------------------------------------------------------------
    // Buttons
    // ------------------------------------------------------------------

    /** Button variants. */
    public enum ButtonStyle { PRIMARY, SECONDARY, DANGER, SUCCESS, OUTLINE, GHOST }

    /**
     * A button with rounded corners painted by hand, so it looks the same on every
     * operating system: hover and pressed colors, a focus ring for keyboard users and a
     * clear disabled state.
     */
    private static final class RoundedButton extends JButton {
        private final ButtonStyle style;

        RoundedButton(String text, ButtonStyle style) {
            super(text);
            this.style = style;
            setFont(Theme.FONT_BUTTON);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            setRolloverEnabled(true);
            setIconTextGap(7);
            updateForeground();
        }

        private void updateForeground() {
            setForeground(switch (style) {
                case PRIMARY, DANGER, SUCCESS -> Theme.ON_PRIMARY;
                case SECONDARY -> Theme.GRAY_700;
                case OUTLINE -> Theme.PRIMARY;
                case GHOST -> Theme.GRAY_600;
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            return new Dimension(size.width, Math.max(size.height, Theme.CONTROL_HEIGHT));
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean hover = getModel().isRollover();
            boolean pressed = getModel().isPressed();
            Color fill;
            Color line = null;
            switch (style) {
                case PRIMARY -> fill = state(Theme.PRIMARY, Theme.PRIMARY_DARK, hover, pressed);
                case DANGER -> fill = state(Theme.DANGER_FILL, Theme.DANGER_FILL.darker(), hover, pressed);
                case SUCCESS -> fill = state(Theme.SUCCESS_FILL, Theme.SUCCESS_FILL.darker(), hover, pressed);
                case SECONDARY -> {
                    fill = pressed ? Theme.GRAY_100 : hover ? Theme.GRAY_50 : Theme.SURFACE;
                    line = Theme.BORDER_STRONG;
                }
                case OUTLINE -> {
                    fill = pressed ? Theme.tint(Theme.PRIMARY, 0.16) : hover ? Theme.tint(Theme.PRIMARY, 0.08)
                            : Theme.SURFACE;
                    line = Theme.tint(Theme.PRIMARY, 0.6);
                }
                default -> fill = pressed ? Theme.GRAY_200 : hover ? Theme.GRAY_100 : null;
            }
            if (!isEnabled()) {
                fill = style == ButtonStyle.GHOST ? null : Theme.GRAY_100;
                line = style == ButtonStyle.GHOST ? null : Theme.GRAY_200;
            }
            int arc = 9 * 2 - 2;
            if (fill != null) {
                if (style == ButtonStyle.PRIMARY || style == ButtonStyle.DANGER || style == ButtonStyle.SUCCESS) {
                    g2.setColor(Theme.shadow(isEnabled() ? 14 : 0));
                    g2.fillRoundRect(0, 1, getWidth(), getHeight() - 1, arc, arc);
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight() - 1, arc, arc);
            }
            if (line != null) {
                g2.setColor(line);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 2, arc, arc);
            }
            if (isFocusOwner() && isEnabled()) {
                g2.setColor(Theme.alpha(Theme.PRIMARY, 110));
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 4, arc, arc);
            }
            g2.dispose();
            Color foreground = getForeground();
            if (!isEnabled()) {
                setForeground(Theme.GRAY_400);
            }
            super.paintComponent(g);
            if (!isEnabled()) {
                setForeground(foreground);
            }
        }

        private static Color state(Color base, Color dark, boolean hover, boolean pressed) {
            return pressed ? dark.darker() : hover ? dark : base;
        }
    }

    /**
     * A button in one of the design system's variants. A leading "+ " in the text is shown as
     * a plus icon, and common actions (Search, Print, Export, Refresh, Delete, View, Edit)
     * get their icon automatically.
     */
    public static JButton button(String text, ButtonStyle style) {
        String label = text;
        Icons.Type icon = null;
        if (text != null && text.startsWith("+ ")) {
            label = text.substring(2);
            icon = Icons.Type.PLUS;
        } else if (text != null) {
            icon = autoIcon(text);
        }
        RoundedButton button = new RoundedButton(label, style);
        if (icon != null) {
            Color color = switch (style) {
                case PRIMARY, DANGER, SUCCESS -> Theme.ON_PRIMARY;
                case OUTLINE -> Theme.PRIMARY;
                default -> Theme.GRAY_600;
            };
            button.setIcon(Icons.get(icon, 16, color));
            button.setDisabledIcon(Icons.get(icon, 16, Theme.GRAY_400));
        }
        return button;
    }

    private static Icons.Type autoIcon(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.equals("search")) {
            return Icons.Type.SEARCH;
        } else if (t.startsWith("print")) {
            return Icons.Type.PRINT;
        } else if (t.startsWith("export") || t.startsWith("save file") || t.startsWith("download")) {
            return Icons.Type.DOWNLOAD;
        } else if (t.equals("refresh") || t.startsWith("refresh ")) {
            return Icons.Type.REFRESH;
        } else if (t.startsWith("delete")) {
            return Icons.Type.TRASH;
        } else if (t.equals("view details") || t.startsWith("view ") || t.startsWith("read ") || t.startsWith("open ")) {
            return Icons.Type.EYE;
        } else if (t.startsWith("edit")) {
            return Icons.Type.EDIT;
        } else if (t.startsWith("update status") || t.startsWith("change status")) {
            return Icons.Type.REFRESH;
        } else if (t.startsWith("send")) {
            return Icons.Type.SEND;
        } else if (t.startsWith("mark all") || t.startsWith("mark as read")) {
            return Icons.Type.CHECK;
        }
        return null;
    }

    public static JButton primaryButton(String text) {
        return button(text, ButtonStyle.PRIMARY);
    }

    public static JButton secondaryButton(String text) {
        return button(text, ButtonStyle.SECONDARY);
    }

    /** A square button that shows only an icon (with a tooltip that names the action). */
    public static JButton iconButton(Icons.Type icon, String tooltip) {
        JButton button = new JButton(Icons.get(icon, 18, Theme.GRAY_600)) {
            @Override
            protected void paintComponent(Graphics g) {
                if (getModel().isRollover() || getModel().isPressed()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(getModel().isPressed() ? Theme.GRAY_200 : Theme.GRAY_100);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setToolTipText(tooltip);
        setAccessibleName(button, tooltip);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT));
        return button;
    }

    /** A text-only button that looks like a hyperlink (underlined while the mouse is over it). */
    public static JButton linkButton(String text) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getModel().isRollover() && isEnabled()) {
                    FontMetrics fm = g.getFontMetrics(getFont());
                    int textWidth = fm.stringWidth(getText());
                    int x = getIcon() == null ? getInsets().left : getInsets().left + getIcon().getIconWidth() + getIconTextGap();
                    int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2 + 2;
                    g.setColor(getForeground());
                    g.drawLine(x, y, x + textWidth, y);
                }
            }
        };
        button.setFont(Theme.FONT_BOLD);
        button.setForeground(Theme.PRIMARY);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    // ------------------------------------------------------------------
    // Inputs and labels
    // ------------------------------------------------------------------

    /** A text field that shows grey hint text while it is empty, optionally with a leading icon. */
    public static class HintTextField extends JTextField {
        private final String hint;
        private final Icon leadingIcon;

        public HintTextField(String hint, int columns) {
            this(hint, columns, null);
        }

        public HintTextField(String hint, int columns, Icon leadingIcon) {
            super(columns);
            this.hint = hint;
            this.leadingIcon = leadingIcon;
            setBorder(Theme.fieldBorder());
            setFont(Theme.FONT);
        }

        @Override
        public Insets getInsets() {
            Insets insets = super.getInsets();
            return leadingIcon == null ? insets
                    : new Insets(insets.top, insets.left + leadingIcon.getIconWidth() + 8, insets.bottom, insets.right);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            return new Dimension(size.width, Math.max(size.height, Theme.CONTROL_HEIGHT));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Insets insets = getInsets();
            if (leadingIcon != null) {
                leadingIcon.paintIcon(this, g2, insets.left - leadingIcon.getIconWidth() - 6,
                        (getHeight() - leadingIcon.getIconHeight()) / 2);
            }
            if (getText().isEmpty() && hint != null) {
                g2.setColor(Theme.GRAY_400);
                g2.setFont(getFont());
                int baseline = (getHeight() + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2;
                g2.drawString(hint, insets.left, baseline);
            }
            g2.dispose();
        }
    }

    public static JTextField textField(String hint) {
        return new HintTextField(hint, 18);
    }

    /** Search field with a magnifier icon. */
    public static JTextField searchField(String hint) {
        return new HintTextField(hint, 18, Icons.get(Icons.Type.SEARCH, 16, Theme.GRAY_400));
    }

    /** Date input: typed as YYYY-MM-DD or picked from a calendar. */
    public static JTextField dateField() {
        return new DateField();
    }

    public static JPasswordField passwordField() {
        JPasswordField field = new JPasswordField(18) {
            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                return new Dimension(size.width, Math.max(size.height, Theme.CONTROL_HEIGHT));
            }
        };
        field.setBorder(Theme.fieldBorder());
        return field;
    }

    public static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 20);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.FONT);
        area.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        return area;
    }

    /** Wraps a text area in a scroll pane with the rounded input border and focus ring. */
    public static JScrollPane scrollArea(JTextArea area) {
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(new RoundedFieldBorder(Theme.RADIUS_SM, 0, 0, 0, 0));
        scroll.getViewport().setBackground(Theme.SURFACE);
        return scroll;
    }

    @SafeVarargs
    public static <T> JComboBox<T> comboBox(T... items) {
        JComboBox<T> combo = new JComboBox<>(items);
        combo.setFont(Theme.FONT);
        combo.setMaximumRowCount(12);
        return combo;
    }

    /**
     * Correct singular or plural wording for a count: every "(s)" in the phrase becomes "s",
     * or disappears when the count is exactly 1 ("1 complaint", "3 complaints").
     */
    public static String plural(long count, String phrase) {
        return phrase.replace("(s)", count == 1 ? "" : "s");
    }

    /** Form label; required fields get a red asterisk. */
    public static JLabel formLabel(String text, boolean required) {
        JLabel label = new JLabel(required
                ? "<html>" + text + " <font color='" + Theme.hex(Theme.DANGER) + "'>*</font></html>" : text);
        label.setFont(Theme.FONT_SMALL_BOLD);
        label.setForeground(Theme.GRAY_700);
        return label;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_HEADING);
        label.setForeground(Theme.TEXT);
        return label;
    }

    /** Small, spaced, upper-case label above a group of content. */
    public static JLabel overline(String text) {
        JLabel label = new JLabel(text.toUpperCase(Locale.ROOT));
        label.setFont(Theme.FONT_CAPTION);
        label.setForeground(Theme.GRAY_500);
        return label;
    }

    public static JLabel secondaryText(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_SMALL);
        label.setForeground(Theme.TEXT_SECONDARY);
        return label;
    }

    /**
     * Text color of a status pill: the status color, darkened (Light Mode) or lightened (Dark
     * Mode) enough to reach at least 4.5:1 contrast on the pill's own tint. The dot keeps the
     * pure status color, and the text carries the meaning, so color is never the only signal.
     */
    public static Color badgeText(Color color) {
        return Theme.ink(color, 0.42);
    }

    /** A status or priority shown as a colored pill with a dot. */
    public static JLabel badge(Object value) {
        return new Badge(value == null ? "-" : value.toString());
    }

    /** Pill label used for statuses outside tables. */
    public static final class Badge extends JLabel {
        private Color color;

        public Badge(String text) {
            super(text);
            setFont(Theme.FONT_SMALL_BOLD);
            setBorder(BorderFactory.createEmptyBorder(3, 20, 3, 10));
            setStatus(text);
        }

        public void setStatus(String text) {
            setText(text);
            Color c = badgeColor(text);
            color = c == null ? Theme.GRAY_500 : c;
            setForeground(badgeText(color));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.tint(color, 0.12));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.setColor(color);
            g2.fillOval(9, getHeight() / 2 - 3, 6, 6);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ------------------------------------------------------------------
    // Containers
    // ------------------------------------------------------------------

    /** A white rounded card with a soft shadow: the basic container of the design system. */
    public static JPanel card(int padding) {
        return new Card(padding);
    }

    /** A left-aligned row of components, used for search and filter bars. */
    public static JPanel toolbar(Component... components) {
        JPanel bar = new JPanel(new WrapLayout(FlowLayout.LEFT, Theme.SMALL_GAP, 4));
        bar.setOpaque(false);
        for (int i = 0; i < components.length; i++) {
            Component component = components[i];
            boolean caption = component instanceof JLabel && !(component instanceof Badge);
            if (caption && i + 1 < components.length && !(components[i + 1] instanceof JLabel)
                    && !(components[i + 1] instanceof AbstractButton)) {
                // A caption ("Status", "From") stays on the same line as its field when the bar wraps.
                JPanel pair = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
                pair.setOpaque(false);
                pair.add(component);
                pair.add(components[++i]);
                bar.add(pair);
            } else {
                bar.add(component);
            }
        }
        return bar;
    }

    /** A vertically stacked panel. */
    public static JPanel verticalBox() {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setOpaque(false);
        return box;
    }

    /**
     * A statistics card: caption, a large number and the icon in a tinted chip.
     *
     * @param title      the card caption (plain text or HTML)
     * @param valueLabel the label that shows (and is later updated with) the number
     * @param accent     the color of the icon chip
     * @param icon       the icon type
     */
    public static JPanel statCard(String title, JLabel valueLabel, Color accent, Icons.Type icon) {
        Card card = new Card(new BorderLayout(0, 8), 16, Theme.RADIUS_LG);
        card.setPadding(14, 16, 14, 14);
        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.setOpaque(false);
        top.add(new JLabel(Icons.chip(icon, 40, accent)), BorderLayout.WEST);
        valueLabel.setFont(Theme.FONT_STAT);
        valueLabel.setForeground(Theme.TEXT);
        top.add(valueLabel, BorderLayout.CENTER);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.FONT_SMALL_BOLD);
        titleLabel.setForeground(Theme.GRAY_500);
        titleLabel.setToolTipText(title.replaceAll("<[^>]+>", " ").trim());
        titleLabel.setMinimumSize(new Dimension(0, 0));
        card.add(top, BorderLayout.CENTER);
        card.add(titleLabel, BorderLayout.SOUTH);
        return card;
    }

    /** Makes a card react to the mouse (hover shadow, hand cursor) and run an action on click. */
    public static <C extends JComponent> C clickable(C component, String tooltip, Runnable action) {
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        component.setFocusable(true);
        if (tooltip != null) {
            component.setToolTipText(tooltip);
            setAccessibleDescription(component, tooltip);
        }
        component.getInputMap(JComponent.WHEN_FOCUSED).put(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "bc.activate");
        component.getInputMap(JComponent.WHEN_FOCUSED).put(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_SPACE, 0), "bc.activate");
        component.getActionMap().put("bc.activate", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                action.run();
            }
        });
        installClickableMouseListener(component, component, action);
        return component;
    }

    /**
     * Mouse events are delivered to the deepest Swing child under the pointer, not bubbled to
     * the card. Install the same activation and hover handling on its existing descendants so the
     * whole card remains clickable, including the icon, caption and statistic.
     */
    private static void installClickableMouseListener(JComponent root, Component target, Runnable action) {
        target.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (javax.swing.SwingUtilities.isLeftMouseButton(e)) {
                    action.run();
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                if (root instanceof Card card) {
                    card.setHover(true);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (root instanceof Card card) {
                    java.awt.Point point = javax.swing.SwingUtilities.convertPoint(target, e.getPoint(), root);
                    if (!root.contains(point)) {
                        card.setHover(false);
                    }
                }
            }
        });
        if (target instanceof Container container) {
            for (Component child : container.getComponents()) {
                installClickableMouseListener(root, child, action);
            }
        }
    }

    // ------------------------------------------------------------------
    // Tables
    // ------------------------------------------------------------------

    private static final String HOVER_ROW = "bc.hoverRow";

    /** Creates a read-only, consistently styled table with row hover and status badges. */
    public static JTable table(TableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(Theme.ROW_HEIGHT);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.GRAY_100);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(false); // sorting is done by Merge Sort in the services
        table.getTableHeader().setReorderingAllowed(false);
        table.setBackground(Theme.SURFACE);
        styleHeader(table.getTableHeader());
        table.setDefaultRenderer(Object.class, new BadgeAwareRenderer());
        table.setDefaultRenderer(Number.class, new BadgeAwareRenderer());
        table.setDefaultRenderer(Integer.class, new BadgeAwareRenderer());
        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                Object old = table.getClientProperty(HOVER_ROW);
                if (old == null || (int) old != row) {
                    table.putClientProperty(HOVER_ROW, row);
                    table.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                table.putClientProperty(HOVER_ROW, -1);
                table.repaint();
            }
        };
        table.addMouseMotionListener(hover);
        table.addMouseListener(hover);
        table.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return table;
    }

    private static void styleHeader(JTableHeader header) {
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, Theme.TABLE_HEADER_HEIGHT));
        header.setBackground(Theme.GRAY_50);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(table,
                        value == null ? "" : value.toString().toUpperCase(Locale.ROOT), false, false, row, column);
                label.setFont(Theme.FONT_CAPTION);
                label.setForeground(Theme.GRAY_500);
                label.setBackground(Theme.GRAY_50);
                label.setOpaque(false);
                label.setToolTipText(value == null ? null : value.toString());
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                        BorderFactory.createEmptyBorder(0, 12, 0, 12)));
                return label;
            }
        });
    }

    /**
     * Table cell renderer that draws status and priority values as colored pills, highlights
     * the row under the mouse and formats dates. Long text shows in full as a tooltip.
     */
    private static final class BadgeAwareRenderer extends DefaultTableCellRenderer {
        private Color badgeColor;
        private boolean selectedRow;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            Object display = formatValue(value);
            super.getTableCellRendererComponent(table, display, selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            Object hover = table.getClientProperty(HOVER_ROW);
            boolean hovered = hover instanceof Integer h && h == row;
            selectedRow = selected;
            setBackground(selected ? Theme.SELECTION : hovered ? Theme.ROW_HOVER : Theme.SURFACE);
            badgeColor = badgeColor(display);
            setForeground(badgeColor != null ? badgeText(badgeColor)
                    : column == 0 ? Theme.TEXT : Theme.GRAY_700);
            setFont(badgeColor != null ? Theme.FONT_SMALL_BOLD : column == 0 ? Theme.FONT_BOLD : Theme.FONT);
            setHorizontalAlignment(value instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEFT);
            String text = display == null ? null : display.toString();
            setToolTipText(text != null && text.length() > 24 ? text : null);
            if (badgeColor != null) {
                setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 12));
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selectedRow) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            if (badgeColor != null) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int textWidth = g2.getFontMetrics(getFont()).stringWidth(getText());
                int pillHeight = 22;
                int y = (getHeight() - pillHeight) / 2;
                int width = Math.min(textWidth + 26, getWidth() - 14);
                g2.setColor(Theme.tint(badgeColor, 0.12));
                g2.fillRoundRect(8, y, width, pillHeight, pillHeight, pillHeight);
                g2.setColor(badgeColor);
                g2.fillOval(15, getHeight() / 2 - 3, 6, 6);
                g2.dispose();
                setOpaque(false);
                super.paintComponent(g);
                setOpaque(true);
            } else {
                super.paintComponent(g);
            }
        }
    }

    /** Converts dates and nulls into the text shown in tables. */
    public static Object formatValue(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE);
        }
        return value;
    }

    public static String format(LocalDateTime value) {
        return value == null ? "-" : value.format(DATE_TIME);
    }

    /** "Just now", "5 min ago", "3 h ago", "Yesterday" or a date (notifications, activity lists). */
    public static String relative(LocalDateTime value) {
        if (value == null) {
            return "-";
        }
        java.time.Duration age = java.time.Duration.between(value, LocalDateTime.now());
        if (age.isNegative()) {
            return value.format(DATE_TIME_LONG);
        }
        long minutes = age.toMinutes();
        if (minutes < 1) {
            return "Just now";
        } else if (minutes < 60) {
            return minutes + " min ago";
        } else if (minutes < 24 * 60) {
            return (minutes / 60) + " h ago";
        } else if (value.toLocalDate().equals(LocalDate.now().minusDays(1))) {
            return "Yesterday " + value.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
        }
        return value.format(DATE_LONG);
    }

    // ------------------------------------------------------------------
    // Messages
    // ------------------------------------------------------------------

    /** Information that needs the user's attention (for example "select a row first"). */
    public static void showInfo(Component parent, String message) {
        Dialogs.message(parent, Dialogs.Kind.INFO, "Information", message);
    }

    /**
     * Confirmation of a completed action. Short messages appear as a toast that disappears by
     * itself; messages with a reference number or several lines open a success dialog, so the
     * user can note them.
     */
    public static void showSuccess(Component parent, String message) {
        if (message.contains("\n") || message.toLowerCase(Locale.ROOT).contains("reference")) {
            Dialogs.message(parent, Dialogs.Kind.SUCCESS, "Success", message);
        } else {
            Toast.show(parent, message, Dialogs.Kind.SUCCESS);
        }
    }

    /** A toast notification (success, information or warning) that needs no answer. */
    public static void toast(Component parent, String message, Dialogs.Kind kind) {
        Toast.show(parent, message, kind);
    }

    public static boolean confirm(Component parent, String message) {
        return Dialogs.confirm(parent, "Please confirm", message, "Yes, continue", isDestructive(message));
    }

    /** A confirmation with a custom button text (for example "Delete", "Publish"). */
    public static boolean confirm(Component parent, String title, String message, String confirmText) {
        return Dialogs.confirm(parent, title, message, confirmText, isDestructive(confirmText + " " + message));
    }

    private static boolean isDestructive(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        return t.contains("delete") || t.contains("cannot be undone") || t.contains("deactivate")
                || t.contains("reject") || t.contains("remove");
    }

    /**
     * Shows an error in a dialog. Expected problems (validation, permissions,
     * database connection) show their own message; anything unexpected shows a
     * general message and is written to the log for debugging.
     */
    public static void showError(Component parent, Throwable error) {
        Throwable cause = error instanceof ExecutionException && error.getCause() != null ? error.getCause() : error;
        String message;
        if (cause instanceof ValidationException || cause instanceof AuthorizationException
                || cause instanceof DataAccessException) {
            message = cause.getMessage();
        } else {
            LOGGER.log(Level.SEVERE, "Unexpected error", cause);
            message = "An unexpected error occurred. Please try again.\nDetails: " + cause;
        }
        boolean validation = cause instanceof ValidationException;
        Dialogs.message(parent, validation ? Dialogs.Kind.WARNING : Dialogs.Kind.ERROR,
                validation ? "Please check your input" : "Something went wrong", message);
    }

    // ------------------------------------------------------------------
    // Background work
    // ------------------------------------------------------------------

    /**
     * Runs slow work (database queries, sorting large lists) on a background
     * thread so the window does not freeze, then updates the UI on the Event
     * Dispatch Thread.
     *
     * <p>While the work runs, {@code trigger} is disabled. This prevents
     * duplicate submissions when the user clicks a button twice.</p>
     *
     * @param trigger   the button or component to disable during the work (may be null)
     * @param work      the background task; it must not touch Swing components
     * @param onSuccess runs on the Event Dispatch Thread with the result
     * @param <T>       the result type
     */
    public static <T> void runAsync(Component trigger, Callable<T> work, Consumer<T> onSuccess) {
        runAsync(trigger, work, onSuccess, null);
    }

    /**
     * Same as {@link #runAsync(Component, Callable, Consumer)}, with an action that runs on
     * the Event Dispatch Thread after the work finished, successfully or not (for example to
     * hide a loading indicator).
     */
    public static <T> void runAsync(Component trigger, Callable<T> work, Consumer<T> onSuccess, Runnable always) {
        if (trigger != null) {
            trigger.setEnabled(false);
        }
        Window window = trigger == null ? null : SwingUtilities.getWindowAncestor(trigger);
        if (window != null) {
            window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                if (trigger != null) {
                    trigger.setEnabled(true);
                }
                if (window != null) {
                    window.setCursor(Cursor.getDefaultCursor());
                }
                if (always != null) {
                    always.run();
                }
                T result;
                try {
                    result = get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (ExecutionException e) {
                    showError(trigger, e);
                    return;
                }
                try {
                    onSuccess.accept(result);
                } catch (RuntimeException e) {
                    showError(trigger, e);
                }
            }
        }.execute();
    }

    /** The button bar at the bottom of every dialog (buttons aligned right). */
    public static JPanel dialogFooter(JButton... buttons) {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Theme.GRAY_50);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        for (JButton button : buttons) {
            footer.add(button);
        }
        return footer;
    }

    /** Standard dialog body: white background with comfortable padding. */
    public static JPanel dialogBody() {
        JPanel body = new JPanel(new BorderLayout(Theme.SMALL_GAP, Theme.SPACE_MD));
        body.setBackground(Theme.SURFACE);
        body.setBorder(BorderFactory.createEmptyBorder(20, 24, 12, 24));
        return body;
    }

    /**
     * Dialog header: icon chip, title and an optional subtitle, used at the top of form and
     * detail dialogs.
     */
    public static JPanel dialogHeader(Icons.Type icon, Color color, String title, String subtitle) {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        if (icon != null) {
            JLabel chip = new JLabel(Icons.chip(icon, 40, color));
            chip.setVerticalAlignment(SwingConstants.TOP);
            header.add(chip, BorderLayout.WEST);
        }
        JPanel text = verticalBox();
        JLabel heading = new JLabel(title);
        heading.setFont(Theme.FONT_HEADING.deriveFont(16f));
        heading.setForeground(Theme.TEXT);
        text.add(heading);
        if (subtitle != null && !subtitle.isBlank()) {
            JLabel sub = new JLabel(subtitle);
            sub.setFont(Theme.FONT_SMALL);
            sub.setForeground(Theme.GRAY_500);
            text.add(javax.swing.Box.createVerticalStrut(2));
            text.add(sub);
        }
        header.add(text, BorderLayout.CENTER);
        return header;
    }

    /** The icon and color that fit a dialog or record title (complaint, request, appointment ...). */
    public static Object[] iconFor(String title) {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
        if (t.contains("emergency")) {
            return new Object[]{Icons.Type.EMERGENCY, Theme.DANGER};
        } else if (t.contains("complaint")) {
            return new Object[]{Icons.Type.COMPLAINTS, Theme.WARNING};
        } else if (t.contains("request") || t.contains("service")) {
            return new Object[]{Icons.Type.REQUESTS, Theme.PRIMARY};
        } else if (t.contains("appointment") || t.contains("schedule")) {
            return new Object[]{Icons.Type.CALENDAR, Theme.SUCCESS};
        } else if (t.contains("announcement")) {
            return new Object[]{Icons.Type.ANNOUNCEMENT, Theme.PRIMARY};
        } else if (t.contains("event")) {
            return new Object[]{Icons.Type.EVENT, Theme.SUCCESS};
        } else if (t.contains("feedback") || t.contains("suggestion")) {
            return new Object[]{Icons.Type.FEEDBACK, Theme.VIOLET};
        } else if (t.contains("lost") || t.contains("found") || t.contains("item")) {
            return new Object[]{Icons.Type.SEARCH, Theme.TEAL};
        } else if (t.contains("message") || t.contains("notification")) {
            return new Object[]{Icons.Type.SEND, Theme.PRIMARY};
        } else if (t.contains("password")) {
            return new Object[]{Icons.Type.LOCK, Theme.PRIMARY};
        } else if (t.contains("resident") || t.contains("profile") || t.contains("account")) {
            return new Object[]{Icons.Type.PROFILE, Theme.NAVY_LIGHT};
        } else if (t.contains("status")) {
            return new Object[]{Icons.Type.REFRESH, Theme.PRIMARY};
        }
        return new Object[]{Icons.Type.EDIT, Theme.PRIMARY};
    }

    /** Creates an empty panel for {@link #addField} (labels above fields, in a grid). */
    public static JPanel formGrid() {
        JPanel grid = new JPanel(new java.awt.GridBagLayout());
        grid.setOpaque(false);
        return grid;
    }

    /**
     * Places a label with its input below it in a form grid.
     *
     * @param grid   a panel created by {@link #formGrid()}
     * @param row    the form row (0, 1, 2, ...)
     * @param column the form column (0 or 1 for two-column forms)
     * @param width  how many columns the field spans
     * @param label  the label shown above the field
     * @param field  the input component
     */
    public static void addField(JPanel grid, int row, int column, int width, JLabel label, Component field) {
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridx = column;
        c.gridy = row * 2;
        c.gridwidth = width;
        c.weightx = 1;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.insets = new Insets(8, column == 0 ? 0 : 8, 4, 8);
        grid.add(label, c);
        c.gridy = row * 2 + 1;
        c.insets = new Insets(0, column == 0 ? 0 : 8, 6, 8);
        grid.add(field, c);
    }

    /** Adds an icon to a button and leaves a little room between icon and text. */
    public static <B extends AbstractButton> B withIcon(B button, Icon icon) {
        button.setIcon(icon);
        button.setIconTextGap(8);
        return button;
    }

    /** Wraps a component in a panel with an empty border of the given size. */
    public static JPanel padded(JComponent component, int top, int left, int bottom, int right) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        panel.add(component);
        return panel;
    }

    /** Uses a font of the theme in the given size (helper for custom labels). */
    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }
}
