package com.barangayconnect.ui.components;

import com.barangayconnect.ui.components.laf.ModernComboBoxUI;
import com.barangayconnect.ui.components.laf.ModernScrollBarUI;
import com.barangayconnect.ui.components.laf.ModernTabbedPaneUI;
import com.barangayconnect.ui.components.laf.ToggleIcon;

import javax.swing.BorderFactory;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.InsetsUIResource;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.metal.OceanTheme;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.font.TextAttribute;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The BarangayConnect design system: every design token (color, type scale, spacing, radius,
 * component height, icon size) used by the user interface, in a Light and a Dark palette.
 *
 * <h2>How the two themes work</h2>
 * <p>Every color constant below is a <em>theme token</em>: a {@link Color} whose value is
 * looked up in the active palette each time it is painted. Screens keep using the same
 * constants ({@code Theme.SURFACE}, {@code Theme.TEXT}, ...) and never store a fixed RGB value,
 * so switching the palette with {@link #setDark(boolean)} and repainting the windows re-colors
 * the whole application immediately, without rebuilding any screen, logging out or restarting.
 * Colors derived from tokens with {@link #tint}, {@link #mix}, {@link #alpha} and {@link #ink}
 * are live as well. {@link ThemeManager} decides which palette is active (Light, Dark or the
 * operating system's setting) and saves each account's choice.</p>
 *
 * <h2>Official palette</h2>
 * <p>Brand: Navy Blue {@code #173B63} (identity, sidebar), Teal Green {@code #287D70} (secondary
 * accent, Resident portal) and Royal Blue {@code #2563EB} (primary actions, Admin portal), on
 * slate neutrals. Status colors keep one meaning everywhere: success {@code #16A36A}, pending
 * {@code #D99028}, rejected {@code #DC4C4C}, information {@code #3B82F6}; Dark Mode uses brighter
 * variants of each so they stay readable on dark surfaces.</p>
 *
 * <p>{@link #install()} applies the tokens to Swing's built-in components (scroll bars, combo
 * boxes, tabs, check boxes, tooltips, menus, file choosers and message boxes) so even standard
 * components follow the design system in both themes.</p>
 */
public final class Theme {

    private static final Logger LOGGER = Logger.getLogger(Theme.class.getName());

    // ------------------------------------------------------------------ palette state

    private static volatile boolean dark;
    /** Increases on every palette change; derived colors recompute when it changes. */
    private static volatile int version;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    /** A color token: one value for Light Mode and one for Dark Mode. */
    private static final class Token extends Color {
        private final int light;
        private final int darkValue;

        Token(int light, int darkValue) {
            super(light, true);
            this.light = light;
            this.darkValue = darkValue;
        }

        @Override
        public int getRGB() {
            return dark ? darkValue : light;
        }

        @Override
        public int hashCode() {
            return getRGB();
        }
    }

    /** A color computed from other tokens (a tint, a mix, a transparent variant). */
    private static final class Derived extends Color {
        private final IntSupplier formula;
        private int cachedVersion = -1;
        private int cached;

        Derived(IntSupplier formula) {
            super(formula.getAsInt(), true);
            this.formula = formula;
        }

        @Override
        public int getRGB() {
            int v = version;
            if (v != cachedVersion) {
                cached = formula.getAsInt();
                cachedVersion = v;
            }
            return cached;
        }

        @Override
        public int hashCode() {
            return getRGB();
        }
    }

    /**
     * The same, as a {@link javax.swing.plaf.UIResource} for Swing's defaults table, so the
     * look and feel may replace it like any default but it still follows the active theme.
     */
    private static final class UiToken extends ColorUIResource {
        private final Color source;

        UiToken(Color source) {
            super(source.getRGB());
            this.source = source;
        }

        @Override
        public int getRGB() {
            return source.getRGB();
        }

        @Override
        public int hashCode() {
            return getRGB();
        }
    }

    private static Color token(int light, int darkValue) {
        return new Token(0xFF000000 | light, 0xFF000000 | darkValue);
    }

    private static Color same(int rgb) {
        return token(rgb, rgb);
    }

    // ------------------------------------------------------------------ brand colors (official)

    /** Navy Blue #173B63: brand identity, Light Mode sidebar, hero banners. */
    public static final Color NAVY = same(0x173B63);
    /** Lighter navy, used as a categorical color (charts, icons); brightened in Dark Mode. */
    public static final Color NAVY_LIGHT = token(0x24507F, 0x7FA6D6);
    public static final Color NAVY_DARK = token(0x10304F, 0x0B1424);
    /** Royal Blue #2563EB: primary buttons, links, focus rings, active states, Admin accent. */
    public static final Color PRIMARY = token(0x2563EB, 0x3B82F6);
    /** Hover / pressed primary. */
    public static final Color PRIMARY_DARK = token(0x1D4ED8, 0x2563EB);
    /** Teal Green #287D70: secondary accent and Resident portal accent. */
    public static final Color TEAL = token(0x287D70, 0x45B5A0);
    public static final Color ACCENT = TEAL;

    // ------------------------------------------------------------------ surfaces and text

    /** Page canvas behind the cards. */
    public static final Color BACKGROUND = token(0xF4F6F9, 0x0F172A);
    /** Cards, dialogs, tables, inputs, the header bar. */
    public static final Color SURFACE = token(0xFFFFFF, 0x1E293B);
    /**
     * Pure white. Use only for content painted on a strong color (text on a primary button, icons
     * on the navy banner); use {@link #SURFACE} for backgrounds.
     */
    public static final Color WHITE = Color.WHITE;
    /** Text and icons on a primary, danger or success fill. */
    public static final Color ON_PRIMARY = Color.WHITE;

    public static final Color TEXT = token(0x1E293B, 0xF1F5F9);
    /** Headings that carry the brand color in Light Mode. */
    public static final Color HEADING = token(0x173B63, 0xF1F5F9);

    // ------------------------------------------------------------------ semantic status colors

    public static final Color SUCCESS = token(0x16A36A, 0x34C38F);
    public static final Color WARNING = token(0xD99028, 0xEDA845);
    /** Danger. (The name ERROR is kept because many screens use it.) */
    public static final Color ERROR = token(0xDC4C4C, 0xF26B6B);
    public static final Color DANGER = ERROR;
    public static final Color INFO = token(0x3B82F6, 0x60A5FA);
    /**
     * Fills of solid danger and success buttons. In Dark Mode these stay deep enough for white
     * text (the brighter DANGER and SUCCESS tokens are for text, icons and dots on dark surfaces).
     */
    public static final Color DANGER_FILL = token(0xC93C3C, 0xC93C3C);
    public static final Color SUCCESS_FILL = token(0x13875A, 0x13875A);
    /** Fill of solid Teal Green buttons (Resident login); deep enough for white text in both themes. */
    public static final Color TEAL_FILL = token(0x287D70, 0x1F7A6A);
    /** Violet used for "in progress" states. */
    public static final Color VIOLET = token(0x6A55C2, 0xA190F2);

    // ------------------------------------------------------------------ neutral (slate) scale
    // In Dark Mode the scale is re-mapped by role: low numbers stay "subtle fill",
    // high numbers stay "strong text", so every screen keeps its hierarchy.

    public static final Color GRAY_25 = token(0xFBFCFD, 0x222E42);
    public static final Color GRAY_50 = token(0xF8FAFC, 0x243248);
    public static final Color GRAY_100 = token(0xF1F5F9, 0x2A3850);
    public static final Color GRAY_200 = token(0xE2E8F0, 0x334155);
    public static final Color GRAY_300 = token(0xCBD5E1, 0x475569);
    public static final Color GRAY_400 = token(0x94A3B8, 0x7D8BA1);
    public static final Color GRAY_500 = token(0x64748B, 0x94A3B8);
    public static final Color GRAY_600 = token(0x475569, 0xB6C2D2);
    public static final Color GRAY_700 = token(0x334155, 0xCBD5E1);
    public static final Color GRAY_900 = token(0x0F172A, 0xF1F5F9);

    public static final Color TEXT_SECONDARY = GRAY_500;
    public static final Color TEXT_MUTED = GRAY_400;
    public static final Color BORDER = token(0xE2E8F0, 0x334155);
    public static final Color BORDER_STRONG = GRAY_300;
    public static final Color ROW_ALT = GRAY_25;
    public static final Color ROW_HOVER = token(0xF1F5FE, 0x273449);
    public static final Color SELECTION = token(0xDCE7FD, 0x1E3A6E);
    public static final Color DISABLED_FILL = token(0xCBD5E1, 0x3A4A61);
    public static final Color DISABLED_TEXT = token(0x94A3B8, 0x64748B);

    // ------------------------------------------------------------------ navigation

    /** Sidebar background: Navy Blue in Light Mode, deep navy in Dark Mode. */
    public static final Color SIDEBAR = token(0x173B63, 0x111C30);
    public static final Color SIDEBAR_TEXT = token(0xC6D3E4, 0xAEBBCD);
    public static final Color SIDEBAR_MUTED = token(0x8CA5C4, 0x6F809A);
    /** Bright accent used on the navy sidebar (active icon, avatar). */
    public static final Color SIDEBAR_HIGHLIGHT = token(0x7DB4F5, 0x60A5FA);
    /** Teal on the navy sidebar (Resident portal active indicator). */
    public static final Color SIDEBAR_TEAL = token(0x5CCBB6, 0x45B5A0);
    public static final Color HEADER = SURFACE;

    public static final Color TOOLTIP_BACKGROUND = token(0x1E293B, 0xE2E8F0);
    public static final Color TOOLTIP_TEXT = token(0xFFFFFF, 0x0F172A);

    // ------------------------------------------------------------------ portal accents

    /** Admin portal accent (Royal Blue). */
    public static final Color ADMIN_ACCENT = PRIMARY;
    /** Resident portal accent (Teal Green). */
    public static final Color RESIDENT_ACCENT = TEAL;

    // ------------------------------------------------------------------ brand (Login and Create Your Account)

    public static final Color BRAND_NAVY = NAVY;
    public static final Color BRAND_NAVY_DARK = token(0x0F2A48, 0x0B1424);
    public static final Color BRAND_BLUE = PRIMARY;
    public static final Color BRAND_GREEN = TEAL;
    public static final Color BRAND_INK = token(0x0F2440, 0xF1F5F9);
    public static final Color BRAND_INK_SOFT = token(0x475569, 0x94A3B8);
    public static final Color BRAND_TEXT_ON_NAVY = same(0xE6EEF8);
    /** Brand gradient (welcome banners): Navy Blue to Teal Green, slightly deeper in Dark Mode. */
    public static final Color HERO_START = token(0x173B63, 0x152F4E);
    public static final Color HERO_END = token(0x287D70, 0x1F6359);

    // ------------------------------------------------------------------ spacing (4-point scale)

    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 12;
    public static final int SPACE_LG = 16;
    public static final int SPACE_XL = 24;
    public static final int SPACE_XXL = 32;
    /** Gap between cards and sections. */
    public static final int GAP = SPACE_LG;
    public static final int SMALL_GAP = SPACE_SM;
    /** Padding inside cards. */
    public static final int CARD_PADDING = 18;

    // ------------------------------------------------------------------ shape and size

    public static final int RADIUS_SM = 6;
    public static final int RADIUS = 10;
    public static final int RADIUS_LG = 14;
    public static final int RADIUS_PILL = 999;
    /** Height of buttons, text fields and combo boxes. */
    public static final int CONTROL_HEIGHT = 36;
    public static final int CONTROL_HEIGHT_SM = 30;
    /** Table row height. */
    public static final int ROW_HEIGHT = 38;
    public static final int TABLE_HEADER_HEIGHT = 38;
    public static final int ICON_SM = 16;
    public static final int ICON = 20;
    public static final int ICON_LG = 24;
    /** Card shadow size in pixels (painted by {@link Card}). */
    public static final int SHADOW = 3;
    public static final int SIDEBAR_WIDTH = 288;
    public static final int SIDEBAR_COLLAPSED_WIDTH = 72;
    public static final int HEADER_HEIGHT = 64;

    // ------------------------------------------------------------------ typography

    private static final String FONT_FAMILY = pickFontFamily();

    /** Body text. */
    public static final Font FONT = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(FONT_FAMILY, Font.BOLD, 12);
    /** Overlines, table headers and sidebar section headings (bold, slightly spaced). */
    public static final Font FONT_CAPTION = tracked(new Font(FONT_FAMILY, Font.BOLD, 11), 0.04f);
    /** Page title in the header. */
    public static final Font FONT_TITLE = new Font(FONT_FAMILY, Font.BOLD, 20);
    /** Large greeting on dashboards. */
    public static final Font FONT_DISPLAY = new Font(FONT_FAMILY, Font.BOLD, 24);
    /** Card titles. */
    public static final Font FONT_HEADING = new Font(FONT_FAMILY, Font.BOLD, 15);
    public static final Font FONT_SUBHEADING = new Font(FONT_FAMILY, Font.BOLD, 14);
    /** Numbers on statistics cards. */
    public static final Font FONT_STAT = new Font(FONT_FAMILY, Font.BOLD, 26);
    public static final Font FONT_BRAND = new Font(FONT_FAMILY, Font.BOLD, 24);
    public static final Font FONT_BUTTON = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);

    /** Returns the theme font in the given style and size (used by the branding screens). */
    public static Font font(int style, float size) {
        return FONT.deriveFont(style, size);
    }

    private Theme() {
    }

    /** Uses Segoe UI on Windows; falls back to other clean fonts elsewhere. */
    private static String pickFontFamily() {
        String[] preferred = {"Segoe UI", "Inter", "Roboto", "Noto Sans", "DejaVu Sans", "Liberation Sans"};
        String[] available;
        try {
            available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        } catch (Exception | Error e) {
            // Headless environments (for example unit tests) cannot list fonts.
            return Font.SANS_SERIF;
        }
        for (String name : preferred) {
            if (Arrays.asList(available).contains(name)) {
                return name;
            }
        }
        return Font.SANS_SERIF;
    }

    private static Font tracked(Font font, float tracking) {
        return font.deriveFont(Map.of(TextAttribute.TRACKING, tracking));
    }

    // ------------------------------------------------------------------ theme switching

    /** Whether the Dark palette is active. */
    public static boolean isDark() {
        return dark;
    }

    /**
     * Activates the Light or Dark palette. Every token and derived color takes its new value
     * at the next repaint; listeners registered with {@link #addChangeListener} are notified.
     * Call on the Event Dispatch Thread; {@link ThemeManager} also repaints all windows.
     */
    public static void setDark(boolean value) {
        if (dark == value) {
            return;
        }
        dark = value;
        version++;
        for (Runnable listener : LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "Theme listener failed", e);
            }
        }
    }

    /**
     * Registers code that must run after the palette changes (for example a component that
     * caches an image). Most components need nothing: tokens re-color themselves.
     */
    public static void addChangeListener(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static void removeChangeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    // ------------------------------------------------------------------ color helpers (all live)

    private static int rgbMix(int a, int b, double t) {
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        return ((int) Math.round(aa + (ba - aa) * t) << 24)
                | ((int) Math.round(ar + (br - ar) * t) << 16)
                | ((int) Math.round(ag + (bg - ag) * t) << 8)
                | (int) Math.round(ab + (bb - ab) * t);
    }

    private static double clamp(double amount) {
        return Math.max(0, Math.min(1, amount));
    }

    /**
     * The color washed onto the card surface: {@code amount} 0 = the surface (white in Light
     * Mode, slate in Dark Mode), 1 = the color itself. Used for soft chips, badges and banners.
     */
    public static Color tint(Color color, double amount) {
        double t = clamp(amount);
        return new Derived(() -> rgbMix(SURFACE.getRGB(), color.getRGB(), t));
    }

    /** Linear mix of two colors ({@code amount} 0 = a, 1 = b); follows both colors' themes. */
    public static Color mix(Color a, Color b, double amount) {
        double t = clamp(amount);
        return new Derived(() -> rgbMix(a.getRGB(), b.getRGB(), t));
    }

    /** The color with an alpha value (0-255); follows the color's theme. */
    public static Color alpha(Color color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return new Derived(() -> (a << 24) | (color.getRGB() & 0xFFFFFF));
    }

    /**
     * A readable text color for a status or accent color shown on its own tint (badge text,
     * pill labels): darker than the color in Light Mode, lighter in Dark Mode.
     *
     * @param amount how strongly to darken (Light Mode); Dark Mode lightens proportionally
     */
    public static Color ink(Color color, double amount) {
        double t = clamp(amount);
        return new Derived(() -> dark
                ? rgbMix(color.getRGB(), 0xFFFFFFFF, Math.min(0.6, t + 0.2))
                : rgbMix(color.getRGB(), 0xFF000000, t));
    }

    /** {@link #ink(Color, double)} with the usual strength. */
    public static Color ink(Color color) {
        return ink(color, 0.2);
    }

    /** Shadow color for cards, menus and toasts; stronger in Dark Mode so depth stays visible. */
    public static Color shadow(int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return new Derived(() -> dark ? (Math.min(255, a * 4) << 24) : (a << 24) | 0x0F172A);
    }

    /** The current value of a color as {@code #RRGGBB}, for HTML labels. */
    public static String hex(Color color) {
        return String.format("#%06X", color.getRGB() & 0xFFFFFF);
    }

    /** A {@link javax.swing.plaf.UIResource} that follows a token, for UI defaults. */
    public static ColorUIResource uiResource(Color color) {
        return new UiToken(color);
    }

    // ------------------------------------------------------------------ install

    /**
     * Metal theme whose base colors are theme tokens, so standard components that the
     * application does not style itself (file choosers, message boxes) follow Dark Mode too.
     */
    private static final class TokenMetalTheme extends OceanTheme {
        private final ColorUIResource primary1 = uiResource(PRIMARY_DARK);
        private final ColorUIResource primary2 = uiResource(tint(PRIMARY, 0.45));
        private final ColorUIResource primary3 = uiResource(SELECTION);
        private final ColorUIResource secondary1 = uiResource(GRAY_400);
        private final ColorUIResource secondary2 = uiResource(BORDER_STRONG);
        private final ColorUIResource secondary3 = uiResource(BACKGROUND);
        private final ColorUIResource black = uiResource(TEXT);
        private final ColorUIResource white = uiResource(SURFACE);
        private final ColorUIResource inactive = uiResource(DISABLED_TEXT);

        @Override
        public String getName() {
            return "BarangayConnect";
        }

        @Override
        protected ColorUIResource getPrimary1() {
            return primary1;
        }

        @Override
        protected ColorUIResource getPrimary2() {
            return primary2;
        }

        @Override
        protected ColorUIResource getPrimary3() {
            return primary3;
        }

        @Override
        protected ColorUIResource getSecondary1() {
            return secondary1;
        }

        @Override
        protected ColorUIResource getSecondary2() {
            return secondary2;
        }

        @Override
        protected ColorUIResource getSecondary3() {
            return secondary3;
        }

        @Override
        protected ColorUIResource getBlack() {
            return black;
        }

        @Override
        protected ColorUIResource getWhite() {
            return white;
        }

        @Override
        public ColorUIResource getInactiveControlTextColor() {
            return inactive;
        }

        @Override
        public ColorUIResource getMenuDisabledForeground() {
            return inactive;
        }

        @Override
        public ColorUIResource getDesktopColor() {
            return secondary3;
        }

        @Override
        public void addCustomEntriesToTable(UIDefaults table) {
            super.addCustomEntriesToTable(table);
            // Ocean paints buttons, scroll bars and toolbars with light gradients; use tokens.
            List<Object> buttonGradient = Arrays.asList(0.3f, 0f, uiResource(SURFACE), uiResource(GRAY_50),
                    uiResource(GRAY_100));
            for (String key : new String[]{"Button.gradient", "CheckBox.gradient", "RadioButton.gradient",
                    "ToggleButton.gradient", "ScrollBar.gradient", "Slider.gradient",
                    "InternalFrame.activeTitleGradient", "MenuBar.gradient", "Slider.focusGradient"}) {
                table.put(key, buttonGradient);
            }
            table.put("Button.rollover", Boolean.TRUE);
            table.put("Button.toolBarBorderBackground", uiResource(BORDER));
            table.put("Button.disabledToolBarBorderBackground", uiResource(BORDER));
            table.put("Label.disabledForeground", inactive);
            table.put("Tree.selectionBorderColor", primary1);
            table.put("Table.gridColor", uiResource(GRAY_100));
            table.put("SplitPane.dividerFocusColor", primary3);
            table.put("TabbedPane.contentAreaColor", uiResource(SURFACE));
            table.put("TabbedPane.borderHightlightColor", uiResource(BORDER));
            table.put("List.focusCellHighlightBorder", BorderFactory.createEmptyBorder());
        }
    }

    /**
     * Applies the theme to Swing's standard components. Must be called once,
     * before the first window is created. Every value is a live token, so a later
     * {@link #setDark(boolean)} needs no second install.
     */
    public static void install() {
        try {
            MetalLookAndFeel.setCurrentTheme(new TokenMetalTheme());
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Could not set the look and feel; using the default.", e);
        }
        UIManager.put("swing.boldMetal", Boolean.FALSE);

        FontUIResource font = new FontUIResource(FONT);
        for (String key : new String[]{"Label", "Button", "TextField", "PasswordField", "TextArea",
                "ComboBox", "CheckBox", "RadioButton", "Table", "TableHeader", "List", "OptionPane",
                "TabbedPane", "Spinner", "ToolTip", "Menu", "MenuItem", "PopupMenu", "TitledBorder",
                "FormattedTextField", "EditorPane", "TextPane", "ProgressBar", "FileChooser", "Tree",
                "ToggleButton", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
            UIManager.put(key + ".font", font);
        }
        UIManager.put("OptionPane.messageFont", font);
        UIManager.put("OptionPane.buttonFont", font);
        UIManager.put("TabbedPane.font", new FontUIResource(FONT_BOLD));

        ColorUIResource background = uiResource(BACKGROUND);
        ColorUIResource surface = uiResource(SURFACE);
        ColorUIResource text = uiResource(TEXT);
        ColorUIResource selection = uiResource(SELECTION);
        ColorUIResource subtle = uiResource(GRAY_50);
        ColorUIResource secondaryText = uiResource(GRAY_500);
        ColorUIResource disabledText = uiResource(DISABLED_TEXT);
        UIManager.put("Panel.background", background);
        UIManager.put("Panel.foreground", text);
        UIManager.put("OptionPane.background", surface);
        UIManager.put("OptionPane.messageForeground", text);
        UIManager.put("OptionPane.foreground", text);
        UIManager.put("Label.foreground", text);
        UIManager.put("Label.background", background);
        for (String key : new String[]{"TextField", "PasswordField", "TextArea", "FormattedTextField", "EditorPane",
                "TextPane"}) {
            UIManager.put(key + ".background", surface);
            UIManager.put(key + ".foreground", text);
            UIManager.put(key + ".selectionBackground", uiResource(tint(PRIMARY, 0.3)));
            UIManager.put(key + ".selectionForeground", text);
            UIManager.put(key + ".caretForeground", text);
            UIManager.put(key + ".inactiveBackground", subtle);
            UIManager.put(key + ".inactiveForeground", disabledText);
            UIManager.put(key + ".disabledBackground", subtle);
        }
        UIManager.put("TextField.inactiveForeground", disabledText);
        UIManager.put("ComboBox.background", surface);
        UIManager.put("ComboBox.foreground", text);
        UIManager.put("ComboBox.buttonBackground", surface);
        UIManager.put("ComboBox.selectionBackground", selection);
        UIManager.put("ComboBox.selectionForeground", text);
        UIManager.put("ComboBox.disabledBackground", subtle);
        UIManager.put("ComboBox.disabledForeground", disabledText);
        UIManager.put("List.background", surface);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", selection);
        UIManager.put("List.selectionForeground", text);
        UIManager.put("Table.background", surface);
        UIManager.put("Table.foreground", text);
        UIManager.put("Table.selectionBackground", selection);
        UIManager.put("Table.selectionForeground", text);
        UIManager.put("Table.gridColor", uiResource(GRAY_100));
        UIManager.put("Table.focusCellHighlightBorder", new BorderUIResource(BorderFactory.createEmptyBorder()));
        UIManager.put("TableHeader.background", subtle);
        UIManager.put("TableHeader.foreground", secondaryText);
        UIManager.put("Tree.background", surface);
        UIManager.put("Tree.textBackground", surface);
        UIManager.put("Tree.textForeground", text);
        UIManager.put("Tree.selectionBackground", selection);
        UIManager.put("Tree.selectionForeground", text);
        UIManager.put("ScrollPane.background", surface);
        UIManager.put("ScrollPane.border", new BorderUIResource(BorderFactory.createEmptyBorder()));
        UIManager.put("Viewport.background", surface);
        UIManager.put("Viewport.foreground", text);
        UIManager.put("Button.focus", new ColorUIResource(new Color(0, 0, 0, 0)));
        UIManager.put("Button.background", surface);
        UIManager.put("Button.foreground", text);
        UIManager.put("Button.select", uiResource(GRAY_100));
        UIManager.put("Button.disabledText", disabledText);
        UIManager.put("ToggleButton.background", surface);
        UIManager.put("ToggleButton.foreground", text);
        UIManager.put("CheckBox.background", surface);
        UIManager.put("CheckBox.foreground", text);
        UIManager.put("CheckBox.disabledText", disabledText);
        UIManager.put("CheckBox.focus", new ColorUIResource(new Color(0, 0, 0, 0)));
        UIManager.put("RadioButton.background", surface);
        UIManager.put("RadioButton.foreground", text);
        UIManager.put("RadioButton.disabledText", disabledText);
        UIManager.put("RadioButton.focus", new ColorUIResource(new Color(0, 0, 0, 0)));
        UIManager.put("CheckBox.icon", ToggleIcon.checkBox());
        UIManager.put("RadioButton.icon", ToggleIcon.radio());
        UIManager.put("CheckBox.iconTextGap", 8);
        UIManager.put("Spinner.background", surface);
        UIManager.put("Spinner.foreground", text);
        UIManager.put("FileChooser.listViewBackground", surface);

        // Inputs: rounded border with a focus ring.
        Border field = new BorderUIResource(fieldBorder());
        UIManager.put("TextField.border", field);
        UIManager.put("PasswordField.border", field);
        UIManager.put("FormattedTextField.border", field);
        UIManager.put("TextField.margin", new InsetsUIResource(0, 0, 0, 0));

        // Tooltips: high contrast in both themes, compact.
        UIManager.put("ToolTip.background", uiResource(TOOLTIP_BACKGROUND));
        UIManager.put("ToolTip.foreground", uiResource(TOOLTIP_TEXT));
        UIManager.put("ToolTip.border", new BorderUIResource(BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        UIManager.put("ToolTip.font", new FontUIResource(FONT_SMALL));

        // Menus (account menu, combo box popups).
        UIManager.put("PopupMenu.background", surface);
        UIManager.put("PopupMenu.border", new BorderUIResource(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(6, 0, 6, 0))));
        for (String key : new String[]{"MenuItem", "Menu", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
            UIManager.put(key + ".background", surface);
            UIManager.put(key + ".foreground", text);
            UIManager.put(key + ".selectionBackground", uiResource(GRAY_100));
            UIManager.put(key + ".selectionForeground", text);
            UIManager.put(key + ".acceleratorForeground", secondaryText);
            UIManager.put(key + ".disabledForeground", disabledText);
        }
        UIManager.put("MenuItem.border", new BorderUIResource(BorderFactory.createEmptyBorder(7, 8, 7, 16)));
        UIManager.put("Separator.foreground", uiResource(BORDER));
        UIManager.put("Separator.background", surface);
        UIManager.put("PopupMenuSeparator.foreground", uiResource(BORDER));
        UIManager.put("PopupMenuSeparator.background", surface);

        // Tabs.
        UIManager.put("TabbedPane.selected", surface);
        UIManager.put("TabbedPane.contentAreaColor", surface);
        UIManager.put("TabbedPane.foreground", secondaryText);
        UIManager.put("TabbedPane.background", background);
        UIManager.put("TabbedPaneUI", ModernTabbedPaneUI.class.getName());

        // Scroll bars and combo boxes painted by the design system.
        UIManager.put("ScrollBarUI", ModernScrollBarUI.class.getName());
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.background", surface);
        UIManager.put("ScrollBar.track", surface);
        UIManager.put("ComboBoxUI", ModernComboBoxUI.class.getName());
        UIManager.put("ComboBox.border", new BorderUIResource(new RoundedFieldBorder(RADIUS_SM, 0, 0, 0, 0)));
        UIManager.put("ComboBox.squareButton", Boolean.FALSE);

        UIManager.put("ProgressBar.foreground", uiResource(PRIMARY));
        UIManager.put("ProgressBar.background", uiResource(GRAY_100));
        UIManager.put("ProgressBar.selectionForeground", text);
        UIManager.put("ProgressBar.selectionBackground", text);
        UIManager.put("ProgressBar.border", new BorderUIResource(BorderFactory.createEmptyBorder()));
        UIManager.put("SplitPane.background", background);

        // Fields repaint their focus ring when the keyboard focus moves.
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener(
                "permanentFocusOwner", e -> {
                    repaintField(e.getOldValue());
                    repaintField(e.getNewValue());
                });
    }

    private static void repaintField(Object value) {
        if (value instanceof java.awt.Component c) {
            c.repaint();
            java.awt.Container parent = c.getParent();
            for (int i = 0; i < 3 && parent != null; i++, parent = parent.getParent()) {
                if (parent instanceof javax.swing.JScrollPane || parent instanceof javax.swing.JComboBox) {
                    parent.repaint();
                }
            }
        }
    }

    /** Rounded input border with inner padding and a focus ring. */
    public static Border fieldBorder() {
        return new RoundedFieldBorder(RADIUS_SM, 7, 10, 7, 10);
    }

    /** Border for card panels (prefer {@link UiFactory#card(int)}, which adds radius and shadow). */
    public static Border cardBorder(int padding) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }
}
