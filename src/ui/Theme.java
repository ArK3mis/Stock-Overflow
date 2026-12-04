package src.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

/**
 * Central place for every colour, font size and display option in the app.
 *
 * COLOUR RULE (60 / 30 / 10)
 *   60%  dominant   : page background and the panels sitting on it  (bg, card)
 *   30%  secondary  : sidebar, table header                         (secondary)
 *   10%  accent     : the important buttons only                    (accent)
 *
 * Text, borders and input fields are neutral tints of the 60% / 30% colours,
 * so the screen never shows more than these three colour families.
 *
 * "Match accent" (default): the 60% and 30% colours are built from the hue of
 * the chosen accent, so changing the accent re-tints the whole app while the
 * accent itself stays the vivid 10% used for important buttons.
 * "Classic navy": the original fixed navy palette, whatever the accent is.
 *
 * Settings are saved with java.util.prefs, so they survive restarts.
 */
public final class Theme {

    private Theme() {
    }

    // =====================================================
    // OPTIONS THE USER CAN CHANGE IN SETTINGS
    // =====================================================

    public enum Mode {
        LIGHT("Light"),
        DARK("Dark");

        public final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    /** The 10% colour. Only important buttons use it. */
    public enum Accent {
        ORANGE("Orange", 0xF28C28),
        BLUE("Blue", 0x3B82F6),
        TEAL("Teal", 0x14B8A6),
        PURPLE("Purple", 0x8B5CF6),
        ROSE("Rose", 0xF43F5E);

        public final String label;
        public final Color color;

        Accent(String label, int rgb) {
            this.label = label;
            this.color = new Color(rgb);
        }
    }

    /** Where the 60% and 30% colours come from. */
    public enum Surface {
        MATCH("Match accent"),
        CLASSIC("Classic navy");

        public final String label;

        Surface(String label) {
            this.label = label;
        }
    }

    public enum TextSize {
        SMALL("Small", 0.92f),
        MEDIUM("Medium", 1.00f),
        LARGE("Large", 1.12f);

        public final String label;
        public final float scale;

        TextSize(String label, float scale) {
            this.label = label;
            this.scale = scale;
        }
    }

    public enum Density {
        COMPACT("Compact", 28),
        COMFORTABLE("Comfortable", 34),
        SPACIOUS("Spacious", 42);

        public final String label;
        public final int rowHeight;

        Density(String label, int rowHeight) {
            this.label = label;
            this.rowHeight = rowHeight;
        }
    }

    // =====================================================
    // PALETTES  (one per mode)
    // =====================================================

    public static final class Palette {

        public final Color bg;                // 60%  page
        public final Color card;              // 60%  panels (a lighter/darker tint of bg)
        public final Color secondary;         // 30%  sidebar + table header
        public final Color onSecondary;       //      text on the 30% colour
        public final Color onSecondaryMuted;  //      small text on the 30% colour
        public final Color control;           //      inputs and quiet buttons (tint of 60%)
        public final Color border;
        public final Color text;
        public final Color muted;

        Palette(Color bg, Color card, Color secondary, Color onSecondary,
                Color onSecondaryMuted, Color control, Color border,
                Color text, Color muted) {

            this.bg = bg;
            this.card = card;
            this.secondary = secondary;
            this.onSecondary = onSecondary;
            this.onSecondaryMuted = onSecondaryMuted;
            this.control = control;
            this.border = border;
            this.text = text;
            this.muted = muted;
        }

        private static Palette of(int bg, int card, int secondary, int onSecondary,
                                  int onSecondaryMuted, int control, int border,
                                  int text, int muted) {

            return new Palette(
                    new Color(bg), new Color(card), new Color(secondary),
                    new Color(onSecondary), new Color(onSecondaryMuted),
                    new Color(control), new Color(border),
                    new Color(text), new Color(muted));
        }
    }

    /** The original fixed navy palettes (used by "Classic navy"). */
    private static final Palette CLASSIC_LIGHT = Palette.of(
            0xF3F5F9,   // bg
            0xFFFFFF,   // card
            0x1B2745,   // secondary
            0xFFFFFF,   // onSecondary
            0xA9B4CE,   // onSecondaryMuted
            0xE9EDF4,   // control
            0xDCE2EC,   // border
            0x1F2A44,   // text
            0x66718B    // muted
    );

    private static final Palette CLASSIC_DARK = Palette.of(
            0x0E1424,   // bg
            0x151D33,   // card
            0x24325A,   // secondary
            0xF1F4FA,   // onSecondary
            0x9FB0D6,   // onSecondaryMuted
            0x1F2943,   // control
            0x2C3859,   // border
            0xE7EBF5,   // text
            0x93A0BD    // muted
    );

    /**
     * Builds the 60% / 30% colours from one hue. Saturation is kept low on
     * the large surfaces so the vivid accent (the 10%) is what stands out.
     */
    private static Palette tinted(boolean dark, float hue) {

        // Warm hues (orange / yellow) turn muddy at low lightness: soften them.
        float warm = (hue > 0.04f && hue < 0.18f) ? 0.75f : 1f;

        if (dark) {
            return new Palette(
                    hsl(hue, 0.34f * warm, 0.085f),   // bg
                    hsl(hue, 0.28f * warm, 0.125f),   // card
                    hsl(hue, 0.36f * warm, 0.19f),    // secondary
                    hsl(hue, 0.30f, 0.96f),           // onSecondary
                    hsl(hue, 0.28f, 0.74f),           // onSecondaryMuted
                    hsl(hue, 0.26f * warm, 0.175f),   // control
                    hsl(hue, 0.24f * warm, 0.25f),    // border
                    hsl(hue, 0.25f, 0.93f),           // text
                    hsl(hue, 0.14f, 0.68f));          // muted
        }

        return new Palette(
                hsl(hue, 0.30f * warm, 0.955f),       // bg
                hsl(hue, 0.35f * warm, 0.995f),       // card
                hsl(hue, 0.42f * warm, 0.17f),        // secondary
                hsl(hue, 0.30f, 0.98f),               // onSecondary
                hsl(hue, 0.26f, 0.76f),               // onSecondaryMuted
                hsl(hue, 0.28f * warm, 0.925f),       // control
                hsl(hue, 0.22f * warm, 0.865f),       // border
                hsl(hue, 0.38f, 0.13f),               // text
                hsl(hue, 0.14f, 0.40f));              // muted
    }

    private static Color hsl(float hue, float saturation, float lightness) {

        float s = Math.max(0f, Math.min(1f, saturation));
        float l = Math.max(0f, Math.min(1f, lightness));

        // HSL -> HSB (java.awt.Color understands HSB)
        float b = l + s * Math.min(l, 1f - l);
        float sb = b == 0f ? 0f : 2f * (1f - l / b);

        return Color.getHSBColor(hue, sb, b);
    }

    private static float hueOf(Color c) {
        return Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null)[0];
    }

    private static Palette build(Mode m) {

        boolean dark = m == Mode.DARK;

        if (surface == Surface.CLASSIC) {
            return dark ? CLASSIC_DARK : CLASSIC_LIGHT;
        }

        return tinted(dark, hueOf(accent.color));
    }

    private static Palette lightPalette;
    private static Palette darkPalette;

    /** Rebuilds both palettes after the accent, surface or mode changed. */
    private static void refreshPalettes() {
        lightPalette = build(Mode.LIGHT);
        darkPalette = build(Mode.DARK);
    }

    // =====================================================
    // CURRENT SETTINGS (loaded from disk)
    // =====================================================

    private static final Preferences PREFS =
            Preferences.userNodeForPackage(Theme.class);

    private static Mode mode = readEnum("mode", Mode.LIGHT);
    private static Accent accent = readEnum("accent", Accent.ORANGE);
    private static TextSize textSize = readEnum("textSize", TextSize.MEDIUM);
    private static Density density = readEnum("density", Density.COMFORTABLE);
    private static Surface surface = readEnum("surface", Surface.MATCH);

    static {
        refreshPalettes();
    }

    private static <E extends Enum<E>> E readEnum(String key, E fallback) {

        try {
            String saved = PREFS.get(key, fallback.name());
            return Enum.valueOf(fallback.getDeclaringClass(), saved);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static void save(String key, Enum<?> value) {

        try {
            PREFS.put(key, value.name());
            PREFS.flush();
        } catch (Exception e) {
            // Settings just won't persist; the app keeps working.
        }
    }

    // ---- getters / setters ----

    public static Mode mode() {
        return mode;
    }

    public static Accent accentChoice() {
        return accent;
    }

    public static TextSize textSize() {
        return textSize;
    }

    public static Density density() {
        return density;
    }

    public static Surface surface() {
        return surface;
    }

    public static void setMode(Mode value) {
        mode = value;
        save("mode", value);
        install();
    }

    public static void setAccent(Accent value) {
        accent = value;
        save("accent", value);
        refreshPalettes();
        install();
    }

    public static void setSurface(Surface value) {
        surface = value;
        save("surface", value);
        refreshPalettes();
        install();
    }

    public static void setTextSize(TextSize value) {
        textSize = value;
        save("textSize", value);
        install();
    }

    public static void setDensity(Density value) {
        density = value;
        save("density", value);
    }

    public static void resetToDefaults() {
        mode = Mode.LIGHT;
        accent = Accent.ORANGE;
        textSize = TextSize.MEDIUM;
        density = Density.COMFORTABLE;
        surface = Surface.MATCH;
        refreshPalettes();
        save("surface", surface);
        save("mode", mode);
        save("accent", accent);
        save("textSize", textSize);
        save("density", density);
        install();
    }

    // =====================================================
    // COLOUR ACCESS
    // =====================================================

    public static Palette palette() {
        return palette(mode);
    }

    /** The palette a mode uses with the current accent and surface (for previews). */
    public static Palette palette(Mode m) {
        return m == Mode.DARK ? darkPalette : lightPalette;
    }

    public static boolean isDark() {
        return mode == Mode.DARK;
    }

    public static Color bg() {
        return palette().bg;
    }

    public static Color card() {
        return palette().card;
    }

    public static Color secondary() {
        return palette().secondary;
    }

    public static Color onSecondary() {
        return palette().onSecondary;
    }

    public static Color onSecondaryMuted() {
        return palette().onSecondaryMuted;
    }

    public static Color control() {
        return palette().control;
    }

    public static Color border() {
        return palette().border;
    }

    public static Color text() {
        return palette().text;
    }

    public static Color muted() {
        return palette().muted;
    }

    public static Color accent() {
        return accent.color;
    }

    /** Text colour that stays readable on top of the accent colour. */
    public static Color onAccent() {
        return onColor(accent.color);
    }

    public static Color accentHover() {
        return mix(accent.color, isDark() ? Color.WHITE : Color.BLACK, 0.14f);
    }

    /** A faint accent wash, used for the selected table row. */
    public static Color accentSoft() {
        return mix(card(), accent.color, isDark() ? 0.28f : 0.18f);
    }

    // ---- status colours: used ONLY for small status dots (OK / low / out) ----

    public static Color statusOk() {
        return isDark() ? new Color(0x3DD598) : new Color(0x1E9E6A);
    }

    public static Color statusWarn() {
        return isDark() ? new Color(0xF5B942) : new Color(0xC47F00);
    }

    public static Color statusBad() {
        return isDark() ? new Color(0xFF6B6B) : new Color(0xD64545);
    }

    /** Subtle stripe for alternate table rows. */
    public static Color stripe() {
        return mix(card(), bg(), 0.55f);
    }

    // =====================================================
    // COLOUR HELPERS
    // =====================================================

    public static Color mix(Color a, Color b, float amountOfB) {

        float t = Math.max(0f, Math.min(1f, amountOfB));

        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * t);
        int g = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t);

        return new Color(r, g, bl);
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    private static double luminance(Color c) {

        double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};

        for (int i = 0; i < 3; i++) {
            v[i] = v[i] <= 0.03928
                    ? v[i] / 12.92
                    : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        }

        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(Color a, Color b) {

        double la = luminance(a);
        double lb = luminance(b);

        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Picks near-black or white, whichever reads better on the given colour. */
    public static Color onColor(Color background) {

        Color dark = new Color(0x111827);

        return contrast(background, dark) >= contrast(background, Color.WHITE)
                ? dark
                : Color.WHITE;
    }

    // =====================================================
    // FONTS
    // =====================================================

    public static final String FONT_FAMILY = "Arial";

    /** Font whose size follows the "Text size" setting. */
    public static Font font(int style, float baseSize) {
        return new Font(
                FONT_FAMILY,
                style,
                Math.round(baseSize * textSize.scale)
        );
    }

    // =====================================================
    // APPLY TO SWING (dialogs, combo popups, tooltips ...)
    // =====================================================

    private static boolean lookAndFeelSet = false;

    /**
     * Pushes the current palette into Swing's defaults, so standard dialogs
     * (JOptionPane, tooltips, combo popups ...) match the chosen theme.
     * Call again after any setting changes, then rebuild the windows.
     */
    public static void install() {

        if (!lookAndFeelSet) {

            try {
                UIManager.setLookAndFeel(
                        UIManager.getCrossPlatformLookAndFeelClassName()
                );
            } catch (Exception e) {
                // Keep the default look and feel.
            }

            lookAndFeelSet = true;
        }

        ColorUIResource bg = res(bg());
        ColorUIResource card = res(card());
        ColorUIResource control = res(control());
        ColorUIResource text = res(text());
        ColorUIResource muted = res(muted());
        ColorUIResource accentRes = res(accent());
        ColorUIResource onAccentRes = res(onAccent());
        ColorUIResource border = res(border());

        // Panels and dialogs
        UIManager.put("Panel.background", card);
        UIManager.put("OptionPane.background", card);
        UIManager.put("OptionPane.messageForeground", text);
        UIManager.put("OptionPane.foreground", text);
        UIManager.put("Label.foreground", text);
        UIManager.put("Label.background", card);
        UIManager.put("RootPane.background", card);

        // Buttons (JOptionPane buttons)
        UIManager.put("Button.background", control);
        UIManager.put("Button.foreground", text);
        UIManager.put("Button.select", res(mix(control(), text(), 0.12f)));
        UIManager.put("Button.focus", accentRes);
        UIManager.put("Button.gradient", null);
        UIManager.put("ButtonUI", "src.ui.Ui$FlatButtonUI");
        UIManager.put("Button.border",
                BorderFactory.createEmptyBorder(8, 20, 8, 20));
        UIManager.put("Button.rollover", Boolean.TRUE);

        // Text input
        for (String key : new String[]{"TextField", "PasswordField", "TextArea", "FormattedTextField"}) {
            UIManager.put(key + ".background", bg);
            UIManager.put(key + ".foreground", text);
            UIManager.put(key + ".caretForeground", text);
            UIManager.put(key + ".selectionBackground", accentRes);
            UIManager.put(key + ".selectionForeground", onAccentRes);
            UIManager.put(key + ".inactiveBackground", control);
            UIManager.put(key + ".border",
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(border(), 1),
                            BorderFactory.createEmptyBorder(6, 9, 6, 9)
                    ));
        }

        // Lists and combo popups
        UIManager.put("List.background", card);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", accentRes);
        UIManager.put("List.selectionForeground", onAccentRes);
        UIManager.put("ComboBox.background", bg);
        UIManager.put("ComboBox.foreground", text);
        UIManager.put("ComboBox.selectionBackground", accentRes);
        UIManager.put("ComboBox.selectionForeground", onAccentRes);

        // Scroll areas
        UIManager.put("ScrollPane.background", card);
        UIManager.put("Viewport.background", card);
        UIManager.put("ScrollBar.background", card);

        // Tooltips
        UIManager.put("ToolTip.background", res(secondary()));
        UIManager.put("ToolTip.foreground", res(onSecondary()));
        UIManager.put("ToolTip.border",
                BorderFactory.createEmptyBorder(4, 8, 4, 8));

        // Check boxes / radios (dialogs)
        UIManager.put("CheckBox.background", card);
        UIManager.put("CheckBox.foreground", text);
        UIManager.put("RadioButton.background", card);
        UIManager.put("RadioButton.foreground", text);

        // Dialog text size follows the setting too
        FontUIResource dialogFont = new FontUIResource(font(Font.PLAIN, 13));
        UIManager.put("OptionPane.messageFont", dialogFont);
        UIManager.put("OptionPane.buttonFont",
                new FontUIResource(font(Font.BOLD, 12)));
        UIManager.put("TextField.font", dialogFont);
        UIManager.put("Label.font", dialogFont);
        UIManager.put("ToolTip.font", new FontUIResource(font(Font.PLAIN, 12)));
    }

    private static ColorUIResource res(Color c) {
        return new ColorUIResource(c);
    }
}
