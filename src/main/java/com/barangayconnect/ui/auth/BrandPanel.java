package com.barangayconnect.ui.auth;

import com.barangayconnect.ui.components.Theme;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The blue branding panel on the left of the Login and Create Your Account screens:
 * logo, system name, barangay name, the three service lines and the blue-green wave.
 *
 * <p>Everything is centre-aligned. The logo is scaled to the window height
 * (larger than the old compact icon), so the layout stays balanced when the
 * window is resized or maximised.</p>
 */
public class BrandPanel extends JPanel {

    private static final Logger LOGGER = Logger.getLogger(BrandPanel.class.getName());
    private static final String LOGO_RESOURCE = "/images/logo.png";
    private static final BufferedImage LOGO = loadLogo();

    private final JLabel logoLabel = new JLabel();
    private final JLabel title = new JLabel("BarangayConnect");
    private final JLabel description = new JLabel(
            "<html><div style='text-align:center'>Service Request and Complaint<br>Management System</div></html>");
    private final JLabel barangay = new JLabel();
    private final JLabel[] serviceLabels = new JLabel[3];
    private int logoHeight = -1;
    private float fontScale = -1;

    /**
     * @param barangayName the barangay shown under the system description
     */
    public BrandPanel(String barangayName) {
        super(new GridBagLayout());
        setOpaque(true);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        centred(title, Color.WHITE);
        centred(description, Theme.BRAND_TEXT_ON_NAVY);
        barangay.setText(barangayName);
        centred(barangay, Color.WHITE);

        logoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoLabel.setHorizontalAlignment(SwingConstants.CENTER);
        logoLabel.getAccessibleContext().setAccessibleName("BarangayConnect logo");

        content.add(logoLabel);
        content.add(Box.createVerticalStrut(26));   // clear space between logo and title
        content.add(title);
        content.add(Box.createVerticalStrut(12));
        content.add(description);
        content.add(Box.createVerticalStrut(16));
        content.add(barangay);
        content.add(Box.createVerticalStrut(22));
        content.add(new Divider());
        content.add(Box.createVerticalStrut(22));
        String[] services = {"Submit and track service requests", "File and monitor community complaints",
                "Fast, organized barangay records"};
        for (int i = 0; i < services.length; i++) {
            serviceLabels[i] = centred(new JLabel(services[i]), Theme.BRAND_TEXT_ON_NAVY);
            content.add(serviceLabels[i]);
            if (i < services.length - 1) {
                content.add(Box.createVerticalStrut(14));
            }
        }

        GridBagConstraints gc = new GridBagConstraints();
        gc.anchor = GridBagConstraints.CENTER;
        gc.weightx = 1;
        gc.weighty = 1;
        add(content, gc);

        // Rescale the logo and keep the content above the wave whenever the size changes.
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updateForSize();
            }
        });
        updateForSize();
    }

    private static JLabel centred(JLabel label, Color color) {
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    /** Height of the wave band at the bottom, in pixels. */
    private int waveHeight() {
        int h = Math.max(getHeight(), 600);
        return Math.min(170, (int) (h * 0.2));
    }

    private void updateForSize() {
        int h = getHeight() <= 0 ? 750 : getHeight();
        // About 26% of the window height: clearly larger than the old 54 px icon, never oversized.
        int target = Math.max(120, Math.min(220, (int) (h * 0.26)));
        if (target != logoHeight) {
            logoHeight = target;
            logoLabel.setIcon(scaledLogo(target));
        }
        // Text grows a little on large or maximised windows (up to +15%), never shrinks below the base size.
        float scale = Math.max(1f, Math.min(1.15f, h / 750f));
        if (scale != fontScale) {
            fontScale = scale;
            title.setFont(Theme.font(Font.BOLD, 34f * scale));
            description.setFont(Theme.font(Font.PLAIN, 18f * scale));
            barangay.setFont(Theme.font(Font.BOLD, 20f * scale));
            for (JLabel service : serviceLabels) {
                service.setFont(Theme.font(Font.PLAIN, 16f * scale));
            }
        }
        // Keep the text above the wave: the bottom inset is part of the wave height.
        setBorder(BorderFactory.createEmptyBorder(24, 32, (int) (waveHeight() * 0.75), 32));
        revalidate();
    }

    private static ImageIcon scaledLogo(int height) {
        if (LOGO == null) {
            return null;
        }
        int width = Math.round(LOGO.getWidth() * (height / (float) LOGO.getHeight()));
        // Draw at twice the size first, then halve: gives smooth edges on all Java versions.
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(LOGO, 0, 0, width, height, null);
        g.dispose();
        return new ImageIcon(scaled);
    }

    private static BufferedImage loadLogo() {
        try (InputStream in = BrandPanel.class.getResourceAsStream(LOGO_RESOURCE)) {
            if (in == null) {
                LOGGER.warning("Logo image not found: " + LOGO_RESOURCE);
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not load the logo image", e);
            return null;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        g2.setPaint(new GradientPaint(0, 0, Theme.BRAND_NAVY, 0, h, Theme.BRAND_NAVY_DARK));
        g2.fillRect(0, 0, w, h);
        paintWave(g2, w, h);
        g2.dispose();
    }

    /** Draws the layered wave along the bottom edge in the official Royal Blue and Teal Green. */
    private void paintWave(Graphics2D g2, int w, int h) {
        float wh = waveHeight();

        // Back layer: teal to lime, rising towards the right.
        Path2D back = new Path2D.Float();
        back.moveTo(0, h - wh * 0.30f);
        back.curveTo(w * 0.30f, h - wh * 0.05f, w * 0.55f, h - wh * 0.30f, w * 0.75f, h - wh * 0.72f);
        back.curveTo(w * 0.86f, h - wh * 0.95f, w * 0.95f, h - wh * 1.0f, w, h - wh * 0.98f);
        back.lineTo(w, h);
        back.lineTo(0, h);
        back.closePath();
        g2.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f, 0.45f, 1f},
                new Color[]{new Color(0x2563EB), new Color(0x287D70), new Color(0x45B5A0)}));
        g2.fill(back);

        // Front layer: bright blue on the left, sweeping down under the green.
        Path2D front = new Path2D.Float();
        front.moveTo(0, h - wh * 0.62f);
        front.curveTo(w * 0.14f, h - wh * 0.86f, w * 0.30f, h - wh * 0.58f, w * 0.46f, h - wh * 0.30f);
        front.curveTo(w * 0.60f, h - wh * 0.08f, w * 0.78f, h - wh * 0.02f, w, h - wh * 0.10f);
        front.lineTo(w, h);
        front.lineTo(0, h);
        front.closePath();
        g2.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(0x2563EB), new Color(0x1F5FBF), new Color(0x287D70)}));
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.92f));
        g2.fill(front);

        // Deep green base on the right gives the wave depth.
        Path2D base = new Path2D.Float();
        base.moveTo(w * 0.45f, h);
        base.curveTo(w * 0.65f, h - wh * 0.12f, w * 0.85f, h - wh * 0.30f, w, h - wh * 0.45f);
        base.lineTo(w, h);
        base.closePath();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.75f));
        g2.setPaint(new GradientPaint(w * 0.45f, 0, new Color(0x1E4E7A), w, 0, new Color(0x287D70)));
        g2.fill(base);
    }

    /** A thin horizontal line that fades out at both ends. */
    private static final class Divider extends JComponent {
        Divider() {
            setAlignmentX(Component.CENTER_ALIGNMENT);
            Dimension size = new Dimension(420, 3);
            setPreferredSize(size);
            setMaximumSize(size);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Color clear = new Color(255, 255, 255, 0);
            Color solid = new Color(255, 255, 255, 170);
            g2.setPaint(new LinearGradientPaint(0, 0, getWidth(), 0, new float[]{0f, 0.5f, 1f},
                    new Color[]{clear, solid, clear}));
            g2.fillRect(0, 1, getWidth(), 2);
            g2.dispose();
        }
    }
}
