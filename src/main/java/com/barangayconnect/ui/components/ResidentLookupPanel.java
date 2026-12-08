package com.barangayconnect.ui.components;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.util.Optional;

/**
 * Admin input for choosing a resident by Resident ID (for walk-in complaints
 * and requests). The "Find" button looks the code up in the resident hash
 * table through {@code ResidentService.findByCode}.
 */
public class ResidentLookupPanel extends JPanel {

    private final AppContext context;
    private final User admin;
    private final JTextField codeField = UiFactory.textField("RES-001");
    private final JButton findButton = UiFactory.secondaryButton("Find");
    private final JLabel resultLabel = UiFactory.secondaryText("Enter a Resident ID and click Find.");
    private Resident selected;

    public ResidentLookupPanel(AppContext context, User admin) {
        super(new BorderLayout(8, 4));
        this.context = context;
        this.admin = admin;
        setOpaque(false);
        add(codeField, BorderLayout.CENTER);
        add(findButton, BorderLayout.EAST);
        add(resultLabel, BorderLayout.SOUTH);
        findButton.addActionListener(e -> find());
        codeField.addActionListener(e -> find());
        // Typing a different code clears the previous selection.
        codeField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void changed() {
                selected = null;
            }

            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                changed();
            }
        });
    }

    private void find() {
        String code = codeField.getText();
        UiFactory.runAsync(findButton, () -> context.getResidentService().findByCode(admin, code),
                (Optional<Resident> found) -> {
                    selected = found.filter(Resident::isActive).orElse(null);
                    if (found.isEmpty()) {
                        resultLabel.setText("No resident found with ID " + code.trim() + ".");
                        resultLabel.setForeground(Theme.ERROR);
                    } else if (!found.get().isActive()) {
                        resultLabel.setText(found.get().getFullName() + " is deactivated.");
                        resultLabel.setForeground(Theme.ERROR);
                    } else {
                        resultLabel.setText("✓ " + found.get().getFullName() + "  -  " + found.get().getAddress());
                        resultLabel.setForeground(Theme.SUCCESS);
                    }
                });
    }

    /** @return the found active resident, or {@code null} if none has been found yet */
    public Resident getSelected() {
        return selected;
    }
}
