package com.barangayconnect.ui.dialogs;

import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.service.AttachmentService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.awt.Color;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.Alert;
import com.barangayconnect.ui.components.Icons;

/**
 * A standard form dialog: labelled fields (required ones marked with a red *), an optional
 * confirmation question, and a submit button that calls a service in the background. The dialog
 * stays open when the service refuses the input, so the user can correct it.
 */
public class FormDialog extends JDialog {

    private final JPanel grid = UiFactory.formGrid();
    private final JPanel body = UiFactory.dialogBody();
    private final JButton submitButton = UiFactory.primaryButton("Submit");
    private int row;
    private Callable<?> action;
    private Consumer<Object> onSuccess;
    private Supplier<String> confirmation;
    private boolean saved;
    private final JPanel headerPanel;

    public FormDialog(Component parent, String title, String heading) {
        super(SwingUtilities.getWindowAncestor(parent) != null ? SwingUtilities.getWindowAncestor(parent)
                : parent instanceof Window w ? w : null, title, ModalityType.APPLICATION_MODAL);
        Object[] icon = UiFactory.iconFor(title + " " + heading);
        headerPanel = UiFactory.dialogHeader((Icons.Type) icon[0], (Color) icon[1], heading,
                "Fields marked * are required.");
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(0, 0, 14, 0)));
        body.add(headerPanel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(grid);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        body.add(scroll, BorderLayout.CENTER);
        JButton cancel = UiFactory.secondaryButton("Cancel");
        cancel.addActionListener(e -> dispose());
        submitButton.addActionListener(e -> submit());
        setLayout(new BorderLayout());
        add(body, BorderLayout.CENTER);
        add(UiFactory.dialogFooter(cancel, submitButton), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(null);
    }

    // ------------------------------------------------------------------ fields

    public <C extends JComponent> C row(String label, boolean required, C field) {
        UiFactory.addField(grid, row++, 0, 1, UiFactory.formLabel(label, required), field);
        return field;
    }

    public JTextField text(String label, boolean required, String hint, String initial) {
        JTextField field = UiFactory.textField(hint);
        if (initial != null) {
            field.setText(initial);
        }
        return row(label, required, field);
    }

    public JTextArea area(String label, boolean required, int rows, String initial) {
        JTextArea area = UiFactory.textArea(rows);
        if (initial != null) {
            area.setText(initial);
        }
        row(label, required, UiFactory.scrollArea(area));
        return area;
    }

    @SafeVarargs
    public final <T> JComboBox<T> combo(String label, boolean required, T selected, T... items) {
        JComboBox<T> box = UiFactory.comboBox(items);
        if (selected != null) {
            box.setSelectedItem(selected);
        }
        return row(label, required, box);
    }

    public <T> JComboBox<T> choose(String label, boolean required, List<T> items, T selected) {
        JComboBox<T> box = new JComboBox<>();
        items.forEach(box::addItem);
        box.setFont(Theme.FONT);
        if (selected != null) {
            box.setSelectedItem(selected);
        }
        return row(label, required, box);
    }

    public JTextField date(String label, boolean required, LocalDate initial) {
        JTextField field = UiFactory.dateField();
        if (initial != null) {
            field.setText(initial.toString());
        }
        return row(label + " (yyyy-mm-dd)", required, field);
    }

    public JTextField time(String label, boolean required, LocalTime initial) {
        JTextField field = UiFactory.textField("HH:mm, e.g. 14:30");
        if (initial != null) {
            field.setText(initial.toString());
        }
        return row(label + " (24-hour)", required, field);
    }

    public JCheckBox check(String text, boolean initial) {
        JCheckBox box = new JCheckBox(text, initial);
        box.setOpaque(false);
        return row("", false, box);
    }

    public AttachmentPicker files(String label, AttachmentService service, boolean imagesOnly, int max) {
        return row(label, false, new AttachmentPicker(service, imagesOnly, max));
    }

    /** A line of explanation inside the form. */
    public JLabel note(String html) {
        JLabel label = new JLabel("<html><div style='width:420px'>" + html + "</div></html>");
        label.setFont(Theme.FONT_SMALL);
        label.setForeground(Theme.TEXT_SECONDARY);
        return row("", false, label);
    }

    /** A highlighted warning above the fields (for example on the Emergency Report form). */
    public void warning(String text, Color color) {
        Alert label = new Alert(text, color, Icons.Type.ALERT_CIRCLE);
        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(body.getComponent(0), BorderLayout.NORTH);
        north.add(label, BorderLayout.CENTER);
        body.add(north, BorderLayout.NORTH);
    }

    // ------------------------------------------------------------------ submit

    /**
     * @param buttonText text of the submit button
     * @param action     the service call; a ValidationException keeps the dialog open
     * @param onSuccess  runs after a successful call (the dialog is already closed)
     */
    @SuppressWarnings("unchecked")
    public <R> FormDialog onSubmit(String buttonText, Callable<R> action, Consumer<R> onSuccess) {
        submitButton.setText(buttonText);
        this.action = action;
        this.onSuccess = value -> onSuccess.accept((R) value);
        return this;
    }

    /** Asks "Are you sure?" with this text before submitting (null text = no question). */
    public FormDialog confirmFirst(Supplier<String> message) {
        this.confirmation = message;
        return this;
    }

    private void submit() {
        if (confirmation != null) {
            String question;
            try {
                question = confirmation.get();
            } catch (RuntimeException e) {
                UiFactory.showError(this, e);
                return;
            }
            if (question != null && !UiFactory.confirm(this, question)) {
                return;
            }
        }
        UiFactory.runAsync(submitButton, action, result -> {
            saved = true;
            dispose();
            if (onSuccess != null) {
                onSuccess.accept(result);
            }
        });
    }

    /** Shows the dialog and waits; true if the form was submitted successfully. */
    public boolean open(int width, int height) {
        setSize(new Dimension(width, height));
        setLocationRelativeTo(getOwner());
        setVisible(true);
        return saved;
    }

    // ------------------------------------------------------------------ parsing helpers

    public static LocalDate parseDate(JTextField field, String label, boolean required) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            if (required) {
                throw new ValidationException(label + " is required.");
            }
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new ValidationException(label + " must be a date like 2026-12-31.");
        }
    }

    public static LocalTime parseTime(JTextField field, String label, boolean required) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            if (required) {
                throw new ValidationException(label + " is required.");
            }
            return null;
        }
        try {
            return LocalTime.parse(text.length() == 4 ? "0" + text : text);
        } catch (DateTimeParseException e) {
            throw new ValidationException(label + " must be a time like 08:00 or 14:30.");
        }
    }
}
