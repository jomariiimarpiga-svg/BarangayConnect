package com.barangayconnect.ui.components;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Shows the files attached to a record with a preview (thumbnail for images) and
 * Open / Save buttons. Every file is loaded through AttachmentService, which checks
 * that the user may see the record the file belongs to.
 */
public class AttachmentListPanel extends JPanel {

    private final AppContext context;
    private final User user;

    public AttachmentListPanel(AppContext context, User user, List<Attachment> attachments) {
        super(new FlowLayout(FlowLayout.LEFT, 8, 4));
        this.context = context;
        this.user = user;
        setOpaque(false);
        if (attachments.isEmpty()) {
            add(UiFactory.secondaryText("No files attached."));
        }
        for (Attachment attachment : attachments) {
            add(tile(attachment));
        }
    }

    private JPanel tile(Attachment attachment) {
        JPanel tile = new JPanel(new BorderLayout(0, 2));
        tile.setBackground(Theme.SURFACE);
        tile.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(4, 4, 4, 4)));
        JLabel picture = new JLabel(Icons.get(attachment.isImage() ? Icons.Type.CAMERA : Icons.Type.REQUESTS, 36,
                Theme.TEXT_SECONDARY), JLabel.CENTER);
        picture.setPreferredSize(new Dimension(120, 90));
        tile.add(picture, BorderLayout.CENTER);
        if (attachment.isImage()) {
            UiFactory.runAsync(null, () -> context.getAttachmentService().open(user, attachment.id()), data -> {
                var icon = AttachmentPicker.thumbnail(data, 88);
                if (icon != null) {
                    picture.setIcon(icon);
                }
            });
        }
        String name = attachment.fileName().length() > 18 ? attachment.fileName().substring(0, 16) + "..."
                : attachment.fileName();
        JLabel caption = UiFactory.secondaryText(name + " (" + attachment.displaySize() + ")");
        caption.setFont(Theme.FONT_SMALL);
        caption.setToolTipText(attachment.fileName());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        buttons.setOpaque(false);
        JButton open = UiFactory.linkButton("Open");
        open.addActionListener(e -> open(attachment));
        JButton save = UiFactory.linkButton("Save");
        save.addActionListener(e -> save(attachment));
        buttons.add(open);
        buttons.add(save);
        JPanel south = UiFactory.verticalBox();
        south.add(caption);
        south.add(buttons);
        tile.add(south, BorderLayout.SOUTH);
        return tile;
    }

    /** Opens the file with the program the computer uses for that type. */
    private void open(Attachment attachment) {
        UiFactory.runAsync(this, () -> {
            byte[] data = context.getAttachmentService().open(user, attachment.id());
            String name = attachment.fileName();
            String suffix = name.contains(".") ? name.substring(name.lastIndexOf('.')) : "";
            Path temp = Files.createTempFile("barangayconnect-", suffix);
            Files.write(temp, data);
            temp.toFile().deleteOnExit();
            return temp;
        }, temp -> {
            try {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    UiFactory.showInfo(this, "Opening files is not supported here. Use Save instead.");
                    return;
                }
                Desktop.getDesktop().open(temp.toFile());
            } catch (IOException e) {
                UiFactory.showError(this, e);
            }
        });
    }

    private void save(Attachment attachment) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(attachment.fileName()));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File target = chooser.getSelectedFile();
        UiFactory.runAsync(this, () -> {
            Files.write(target.toPath(), context.getAttachmentService().open(user, attachment.id()));
            return target;
        }, saved -> UiFactory.showSuccess(this, "Saved to\n" + saved.getAbsolutePath()));
    }
}
