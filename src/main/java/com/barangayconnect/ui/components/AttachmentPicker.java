package com.barangayconnect.ui.components;

import com.barangayconnect.model.PendingFile;
import com.barangayconnect.service.AttachmentService;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lets the user choose optional files for a form (evidence photos, documents, item photos),
 * with a preview: a thumbnail for images, the file name and size for documents.
 * Each file is checked (type, content, size) as soon as it is chosen.
 */
public class AttachmentPicker extends JPanel {

    private final AttachmentService attachments;
    private final boolean imagesOnly;
    private final int maxFiles;
    private final List<PendingFile> files = new ArrayList<>();
    private final JPanel previews = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JButton addButton;

    public AttachmentPicker(AttachmentService attachments, boolean imagesOnly, int maxFiles) {
        super(new BorderLayout(0, 4));
        this.attachments = attachments;
        this.imagesOnly = imagesOnly;
        this.maxFiles = Math.min(maxFiles, AttachmentService.MAX_FILES);
        setOpaque(false);
        previews.setOpaque(false);
        addButton = UiFactory.withIcon(UiFactory.secondaryButton(imagesOnly ? "Add photo" : "Add file"),
                Icons.get(Icons.Type.FOLDER, 16, Theme.TEXT));
        addButton.addActionListener(e -> choose());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        top.setOpaque(false);
        top.add(addButton);
        top.add(UiFactory.secondaryText("   " + (imagesOnly ? AttachmentService.IMAGES_TEXT
                : AttachmentService.ALLOWED_TEXT) + " (max " + this.maxFiles + ")"));
        add(top, BorderLayout.NORTH);
        add(previews, BorderLayout.CENTER);
    }

    public List<PendingFile> getFiles() {
        return List.copyOf(files);
    }

    private void choose() {
        JFileChooser chooser = new JFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(imagesOnly
                ? new FileNameExtensionFilter("Images (JPG, PNG, GIF)", "jpg", "jpeg", "png", "gif")
                : new FileNameExtensionFilter("Photos and documents", "jpg", "jpeg", "png", "gif", "pdf", "doc", "docx"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        for (File file : chooser.getSelectedFiles()) {
            if (files.size() >= maxFiles) {
                UiFactory.showInfo(this, UiFactory.plural(maxFiles, "You can attach at most " + maxFiles + " file(s)."));
                break;
            }
            try {
                add(attachments.readFile(file.toPath(), imagesOnly));
            } catch (RuntimeException e) {
                UiFactory.showError(this, e);
            }
        }
    }

    /** Adds an already-read file (also used by tests). */
    public void add(PendingFile file) {
        files.add(file);
        previews.add(previewTile(file));
        addButton.setEnabled(files.size() < maxFiles);
        revalidate();
        repaint();
    }

    private JPanel previewTile(PendingFile file) {
        JPanel tile = new JPanel(new BorderLayout(0, 2));
        tile.setBackground(Theme.SURFACE);
        tile.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(4, 4, 4, 4)));
        JLabel picture = new JLabel(thumbnail(file.data(), 72), JLabel.CENTER);
        if (picture.getIcon() == null) {
            picture.setIcon(Icons.get(Icons.Type.REQUESTS, 40, Theme.TEXT_SECONDARY));
        }
        picture.setPreferredSize(new Dimension(96, 76));
        tile.add(picture, BorderLayout.CENTER);
        String name = file.fileName().length() > 16 ? file.fileName().substring(0, 14) + "..." : file.fileName();
        JLabel caption = UiFactory.secondaryText(name + " (" + Math.max(1, file.size() / 1024) + " KB)");
        caption.setFont(Theme.FONT_SMALL);
        tile.add(caption, BorderLayout.SOUTH);
        JButton remove = UiFactory.linkButton("Remove");
        remove.addActionListener(e -> {
            files.remove(file);
            previews.remove(tile);
            addButton.setEnabled(true);
            previews.revalidate();
            previews.repaint();
        });
        tile.add(remove, BorderLayout.NORTH);
        return tile;
    }

    /** A scaled preview of image bytes, or null when the bytes are not an image. */
    public static ImageIcon thumbnail(byte[] data, int size) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) {
                return null;
            }
            double scale = Math.min((double) size / image.getWidth(), (double) size / image.getHeight());
            int w = Math.max(1, (int) (image.getWidth() * Math.min(1, scale)));
            int h = Math.max(1, (int) (image.getHeight() * Math.min(1, scale)));
            return new ImageIcon(image.getScaledInstance(w, h, Image.SCALE_SMOOTH));
        } catch (IOException e) {
            return null;
        }
    }
}
