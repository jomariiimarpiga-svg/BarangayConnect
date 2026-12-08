package com.barangayconnect.ui.components;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

/**
 * Message, confirmation, input and choice dialogs of the design system. They replace
 * {@code JOptionPane} everywhere, so every message in the application has the same look:
 * an icon in a colored chip, a title, the message, and buttons aligned right (Enter = main
 * button, Esc = cancel).
 */
public final class Dialogs {

    /** Kind of message; decides the icon and color. */
    public enum Kind {
        INFO(Theme.INFO, Icons.Type.INFO),
        SUCCESS(Theme.SUCCESS, Icons.Type.CHECK_CIRCLE),
        WARNING(Theme.WARNING, Icons.Type.ALERT_CIRCLE),
        ERROR(Theme.DANGER, Icons.Type.ALERT_CIRCLE),
        QUESTION(Theme.PRIMARY, Icons.Type.HELP),
        DANGER(Theme.DANGER, Icons.Type.ALERT_CIRCLE);

        final Color color;
        final Icons.Type icon;

        Kind(Color color, Icons.Type icon) {
            this.color = color;
            this.icon = icon;
        }
    }

    private Dialogs() {
    }

    // ------------------------------------------------------------------ public API

    public static void message(Component parent, Kind kind, String title, String message) {
        show(parent, kind, title, message, null, new String[]{"OK"}, 0, -1);
    }

    /** A Yes/No question; true if the user chose the confirm button. */
    public static boolean confirm(Component parent, String title, String message, String confirmText,
                                  boolean danger) {
        int choice = show(parent, danger ? Kind.DANGER : Kind.QUESTION, title, message, null,
                new String[]{"Cancel", confirmText}, 1, 0);
        return choice == 1;
    }

    /**
     * Asks for a line or paragraph of text.
     *
     * @return the text (trimmed), or null when the user cancelled
     */
    public static String input(Component parent, String title, String message, String initial, boolean multiline) {
        javax.swing.text.JTextComponent textComponent;
        JComponent field;
        if (multiline) {
            JTextArea area = UiFactory.textArea(4);
            textComponent = area;
            field = UiFactory.scrollArea(area);
        } else {
            javax.swing.JTextField line = UiFactory.textField("");
            textComponent = line;
            field = line;
        }
        if (initial != null) {
            textComponent.setText(initial);
        }
        int choice = show(parent, Kind.QUESTION, title, message, field, new String[]{"Cancel", "OK"}, 1, 0);
        return choice == 1 ? textComponent.getText().trim() : null;
    }

    /**
     * Lets the user pick one value from a list.
     *
     * @return the chosen value, or null when the user cancelled
     */
    @SuppressWarnings("unchecked")
    public static <T> T choose(Component parent, String title, String message, T[] options, T initial) {
        JComboBox<T> box = UiFactory.comboBox(options);
        if (initial != null) {
            box.setSelectedItem(initial);
        }
        int choice = show(parent, Kind.QUESTION, title, message, box, new String[]{"Cancel", "OK"}, 1, 0);
        return choice == 1 ? (T) box.getSelectedItem() : null;
    }

    /**
     * A message with custom buttons, listed left to right; the last one is the main button.
     *
     * @return the index of the chosen button, or -1 when the dialog was closed
     */
    public static int options(Component parent, Kind kind, String title, String message, String... buttons) {
        return show(parent, kind, title, message, null, buttons, buttons.length - 1, -1);
    }

    // ------------------------------------------------------------------ implementation

    private static int show(Component parent, Kind kind, String title, String message, JComponent extra,
                            String[] buttons, int defaultIndex, int cancelIndex) {
        Window owner = ownerOf(parent);
        JDialog dialog = new JDialog(owner, title == null ? "BarangayConnect" : title,
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setName("bc.dialog");
        int[] result = {cancelIndex};

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setBackground(Theme.SURFACE);
        body.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));
        JLabel icon = new JLabel(Icons.chip(kind.icon, 44, kind.color));
        icon.setVerticalAlignment(SwingConstants.TOP);
        body.add(icon, BorderLayout.WEST);

        JPanel text = UiFactory.verticalBox();
        JLabel heading = new JLabel(title == null ? "BarangayConnect" : title);
        heading.setFont(Theme.FONT_HEADING.deriveFont(16f));
        heading.setForeground(Theme.TEXT);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(heading);
        if (message != null && !message.isBlank()) {
            JLabel label = new JLabel("<html><div style='width:340px'>" + toHtml(message) + "</div></html>");
            label.setFont(Theme.FONT);
            label.setForeground(Theme.GRAY_600);
            label.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            text.add(label);
        }
        if (extra != null) {
            JPanel holder = new JPanel(new BorderLayout());
            holder.setOpaque(false);
            holder.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
            holder.add(extra);
            holder.setAlignmentX(Component.LEFT_ALIGNMENT);
            text.add(holder);
        }
        body.add(text, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Theme.GRAY_50);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JButton defaultButton = null;
        for (int i = 0; i < buttons.length; i++) {
            boolean main = i == defaultIndex;
            UiFactory.ButtonStyle style = !main ? UiFactory.ButtonStyle.SECONDARY
                    : kind == Kind.DANGER ? UiFactory.ButtonStyle.DANGER : UiFactory.ButtonStyle.PRIMARY;
            JButton button = UiFactory.button(buttons[i], style);
            button.setName("dialog.button." + i);
            int index = i;
            button.addActionListener(e -> {
                result[0] = index;
                dialog.dispose();
            });
            footer.add(button);
            if (main) {
                defaultButton = button;
            }
        }

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Theme.SURFACE);
        content.add(body, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        JRootPane root = dialog.getRootPane();
        root.setDefaultButton(extra instanceof javax.swing.JScrollPane ? null : defaultButton);
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        root.getActionMap().put("close", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                result[0] = cancelIndex;
                dialog.dispose();
            }
        });
        dialog.setResizable(false);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        JButton focus = defaultButton;
        SwingUtilities.invokeLater(() -> {
            if (extra != null) {
                Component target = extra instanceof javax.swing.JScrollPane sp ? sp.getViewport().getView() : extra;
                target.requestFocusInWindow();
            } else if (focus != null) {
                focus.requestFocusInWindow();
            }
        });
        dialog.setVisible(true);
        return result[0];
    }

    /** The window that owns the dialog: the parent's window, or the active window. */
    static Window ownerOf(Component parent) {
        Window window = parent == null ? null
                : parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent);
        if (window == null || !window.isShowing()) {
            Window active = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
            if (active != null) {
                return active;
            }
            for (Window w : Window.getWindows()) {
                if (w.isShowing() && w instanceof javax.swing.JFrame) {
                    return w;
                }
            }
        }
        return window;
    }

    private static String toHtml(String text) {
        if (text.startsWith("<html>")) {
            return text.substring(6).replace("</html>", "");
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
