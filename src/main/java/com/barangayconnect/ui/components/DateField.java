package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Date input of the design system: the date can be typed as YYYY-MM-DD or picked from a
 * calendar that opens when the calendar icon (or Alt+Down) is used. The field stays a normal
 * text field, so every existing check of the typed text keeps working.
 */
public class DateField extends UiFactory.HintTextField {

    private static final int ICON_AREA = 30;

    public DateField() {
        super("YYYY-MM-DD", 10);
        setToolTipText("Type a date as YYYY-MM-DD or click the calendar");
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled() && e.getX() >= getWidth() - ICON_AREA) {
                    openCalendar();
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(e.getX() >= getWidth() - ICON_AREA ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
            }
        });
        getInputMap().put(javax.swing.KeyStroke.getKeyStroke("alt DOWN"), "openCalendar");
        getActionMap().put("openCalendar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                openCalendar();
            }
        });
    }

    @Override
    public Insets getInsets() {
        Insets insets = super.getInsets();
        return new Insets(insets.top, insets.left, insets.bottom, insets.right + ICON_AREA - 6);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Icons.get(Icons.Type.CALENDAR, 16, isEnabled() ? Theme.GRAY_500 : Theme.GRAY_300)
                .paintIcon(this, g, getWidth() - ICON_AREA + 4, (getHeight() - 16) / 2);
    }

    /** The typed date, or null when the field is empty or not a valid date. */
    public LocalDate getDate() {
        try {
            String text = getText().trim();
            return text.isEmpty() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public void setDate(LocalDate date) {
        setText(date == null ? "" : date.toString());
    }

    private void openCalendar() {
        LocalDate selected = getDate();
        JPopupMenu popup = new JPopupMenu();
        popup.setName("bc.calendar");
        CalendarPanel calendar = new CalendarPanel(selected == null ? LocalDate.now() : selected, selected, date -> {
            setDate(date);
            popup.setVisible(false);
            requestFocusInWindow();
            postActionEvent();
        });
        popup.add(calendar);
        popup.show(this, 0, getHeight() + 2);
    }

    /** Month view: header with previous/next month, weekday names and a grid of days. */
    static final class CalendarPanel extends JPanel {
        private YearMonth month;
        private final LocalDate selected;
        private final java.util.function.Consumer<LocalDate> onPick;
        private final JLabel title = new JLabel("", SwingConstants.CENTER);
        private final JPanel days = new JPanel(new GridLayout(0, 7, 2, 2));

        CalendarPanel(LocalDate shown, LocalDate selected, java.util.function.Consumer<LocalDate> onPick) {
            super(new BorderLayout(0, 6));
            this.month = YearMonth.from(shown);
            this.selected = selected;
            this.onPick = onPick;
            setBackground(Theme.SURFACE);
            setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

            JPanel header = new JPanel(new BorderLayout());
            header.setOpaque(false);
            JButton previous = navButton(Icons.Type.CHEVRON_LEFT, "Previous month");
            JButton next = navButton(Icons.Type.CHEVRON_RIGHT, "Next month");
            previous.addActionListener(e -> {
                month = month.minusMonths(1);
                rebuild();
            });
            next.addActionListener(e -> {
                month = month.plusMonths(1);
                rebuild();
            });
            title.setFont(Theme.FONT_BOLD);
            title.setForeground(Theme.TEXT);
            header.add(previous, BorderLayout.WEST);
            header.add(title, BorderLayout.CENTER);
            header.add(next, BorderLayout.EAST);
            add(header, BorderLayout.NORTH);

            days.setOpaque(false);
            add(days, BorderLayout.CENTER);

            JButton today = UiFactory.linkButton("Today");
            today.addActionListener(e -> onPick.accept(LocalDate.now()));
            JPanel south = new JPanel(new BorderLayout());
            south.setOpaque(false);
            south.add(today, BorderLayout.WEST);
            add(south, BorderLayout.SOUTH);
            rebuild();
        }

        private static JButton navButton(Icons.Type icon, String tip) {
            JButton button = new JButton(Icons.get(icon, 16, Theme.GRAY_600));
            button.setContentAreaFilled(false);
            button.setBorderPainted(false);
            button.setFocusable(false);
            button.setToolTipText(tip);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setPreferredSize(new Dimension(30, 28));
            return button;
        }

        private void rebuild() {
            title.setText(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear());
            days.removeAll();
            for (DayOfWeek day : new DayOfWeek[]{DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY}) {
                JLabel name = new JLabel(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).substring(0, 2),
                        SwingConstants.CENTER);
                name.setFont(Theme.FONT_CAPTION);
                name.setForeground(Theme.GRAY_400);
                days.add(name);
            }
            int offset = month.atDay(1).getDayOfWeek().getValue() % 7;
            for (int i = 0; i < offset; i++) {
                days.add(new JLabel());
            }
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                days.add(new DayButton(month.atDay(d)));
            }
            revalidate();
            repaint();
        }

        private final class DayButton extends JButton {
            private final LocalDate date;

            DayButton(LocalDate date) {
                super(String.valueOf(date.getDayOfMonth()));
                this.date = date;
                setName("bc.calendar.day." + date);
                setFont(Theme.FONT_SMALL);
                setContentAreaFilled(false);
                setBorderPainted(false);
                setFocusPainted(false);
                setRolloverEnabled(true);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setPreferredSize(new Dimension(32, 30));
                setMargin(new Insets(0, 0, 0, 0));
                boolean isSelected = date.equals(selected);
                setForeground(isSelected ? Color.WHITE : Theme.TEXT);
                addActionListener(e -> onPick.accept(date));
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int size = Math.min(getWidth(), getHeight()) - 2;
                int x = (getWidth() - size) / 2;
                int y = (getHeight() - size) / 2;
                if (date.equals(selected)) {
                    g2.setColor(Theme.PRIMARY);
                    g2.fillRoundRect(x, y, size, size, 10, 10);
                } else if (getModel().isRollover()) {
                    g2.setColor(Theme.GRAY_100);
                    g2.fillRoundRect(x, y, size, size, 10, 10);
                }
                if (date.equals(LocalDate.now()) && !date.equals(selected)) {
                    g2.setColor(Theme.PRIMARY);
                    g2.drawRoundRect(x, y, size - 1, size - 1, 10, 10);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        }
    }
}
