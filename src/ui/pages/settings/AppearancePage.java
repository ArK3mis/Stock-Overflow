package src.ui.pages.settings;

import src.ui.pages.Page;

import src.ui.Theme;
import src.ui.Ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Settings > Appearance: light or dark, accent colour, text size and table row height. */
public class AppearancePage extends Page {

    public AppearancePage(Nav nav) {

        super(nav, "Appearance", "Customize how Stock Overflow looks. Changes apply right away and are remembered.");

        Ui.ScrollPanel content = new Ui.ScrollPanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);

        // ---------- Theme ----------
        Ui.Card appearance = settingsCard("Theme");

        JPanel tiles = Ui.panel(new FlowLayout(FlowLayout.LEFT, 14, 0));

        for (Theme.Mode mode : Theme.Mode.values()) {

            ModeTile tile = new ModeTile(mode, Theme.mode() == mode);

            tile.setOnClick(() -> {
                if (Theme.mode() != mode) {
                    Theme.setMode(mode);
                    SwingUtilities.invokeLater(nav::rebuild);
                }
            });

            tiles.add(tile);
        }

        appearance.add(settingRow("Mode", "Light or dark. Dark is easier on the eyes at night.", tiles));
        appearance.add(settingDivider());

        JPanel swatches = Ui.panel(new FlowLayout(FlowLayout.LEFT, 12, 0));

        for (Theme.Accent accent : Theme.Accent.values()) {

            Swatch swatch = new Swatch(accent, Theme.accentChoice() == accent);

            swatch.setOnClick(() -> {
                if (Theme.accentChoice() != accent) {
                    Theme.setAccent(accent);
                    SwingUtilities.invokeLater(nav::rebuild);
                }
            });

            swatches.add(swatch);
        }

        appearance.add(settingRow("Accent color", "The 10% color. It is used only for the important buttons.", swatches));
        appearance.add(settingDivider());
        appearance.add(settingRow("Background color", "Tint the background with the accent, or keep classic navy.",
                new Ui.Segmented<>(Theme.Surface.values(), Theme.surface(), 150, v -> {
                    Theme.setSurface(v);
                    SwingUtilities.invokeLater(nav::rebuild);
                })));
        appearance.add(settingDivider());
        appearance.add(settingRow("Color balance", "60% background, 30% sidebar and headers, 10% accent.", new RatioBar()));

        // ---------- Display ----------
        Ui.Card display = settingsCard("Display");

        display.add(settingRow("Text size", "Make text smaller or larger everywhere.",
                new Ui.Segmented<>(Theme.TextSize.values(), Theme.textSize(), 118, t -> {
                    Theme.setTextSize(t);
                    SwingUtilities.invokeLater(nav::rebuild);
                })));

        display.add(settingDivider());

        display.add(settingRow("Table row height", "Fit more rows on screen, or give rows more room.",
                new Ui.Segmented<>(Theme.Density.values(), Theme.density(), 118, d -> {
                    Theme.setDensity(d);
                    SwingUtilities.invokeLater(nav::rebuild);
                })));

        JButton reset = Ui.button("Reset appearance", Ui.ButtonKind.SECONDARY);
        reset.addActionListener(e -> {
            Theme.resetToDefaults();
            SwingUtilities.invokeLater(nav::rebuild);
        });

        JPanel resetRow = Ui.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        resetRow.add(reset);

        content.add(capWidth(appearance));
        content.add(Box.createVerticalStrut(16));
        content.add(capWidth(display));
        content.add(Box.createVerticalStrut(16));
        content.add(capWidth(resetRow));

        setBody(Ui.scrollBody(content));
    }

    @Override
    public void onShow() {
        setStatus(" ");
    }

    private static final int MAX_WIDTH = 880;

    private JComponent capWidth(JComponent c) {

        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(MAX_WIDTH, c.getPreferredSize().height));

        return c;
    }

    private Ui.Card settingsCard(String title) {

        Ui.Card card = new Ui.Card(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(18, 22, 12, 22));

        card.add(Ui.label(title, Font.BOLD, 16, Theme.text()));
        card.add(Box.createVerticalStrut(10));

        return card;
    }

    private JPanel settingRow(String title, String description, JComponent control) {

        JPanel row = Ui.panel(new BorderLayout(20, 0));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(new EmptyBorder(12, 0, 12, 0));

        JPanel text = Ui.column();
        text.add(Ui.label(title, Font.BOLD, 13, Theme.text()));
        text.add(Box.createVerticalStrut(3));
        text.add(Ui.label(description, Font.PLAIN, 12, Theme.muted()));

        JPanel textWrap = Ui.panel(new BorderLayout());
        textWrap.add(text, BorderLayout.NORTH);
        textWrap.setPreferredSize(new Dimension(410, 10));

        JPanel controlWrap = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        controlWrap.add(control);

        row.add(textWrap, BorderLayout.WEST);
        row.add(controlWrap, BorderLayout.CENTER);

        int height = Math.max(text.getPreferredSize().height, control.getPreferredSize().height) + 24;

        row.setPreferredSize(new Dimension(100, height));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));

        return row;
    }

    private JComponent settingDivider() {

        JPanel line = new JPanel() {

            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.border());
                g.fillRect(0, 0, getWidth(), 1);
            }
        };

        line.setOpaque(false);
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        line.setPreferredSize(new Dimension(100, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));

        return line;
    }

    private static class ModeTile extends JComponent {

        private final Theme.Mode mode;
        private final boolean selected;
        private Runnable onClick = () -> {
        };

        ModeTile(Theme.Mode mode, boolean selected) {

            this.mode = mode;
            this.selected = selected;

            setPreferredSize(new Dimension(170, 118));
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        void setOnClick(Runnable r) {
            onClick = r;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            Theme.Palette p = Theme.palette(mode);

            int w = getWidth() - 2;
            int h = 84;

            // preview frame
            g2.setColor(p.bg);
            g2.fillRoundRect(1, 1, w, h, 12, 12);

            // mini sidebar (30%)
            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(1, 1, w, h, 12, 12));
            g2.setColor(p.secondary);
            g2.fillRect(1, 1, 38, h);

            // mini nav pill (accent)
            g2.setColor(Theme.accent());
            g2.fillRoundRect(8, 14, 24, 7, 4, 4);

            g2.setColor(p.onSecondaryMuted);
            g2.fillRoundRect(8, 27, 24, 5, 3, 3);
            g2.fillRoundRect(8, 37, 24, 5, 3, 3);

            // mini cards
            g2.setColor(p.card);
            g2.fillRoundRect(48, 12, 36, 20, 5, 5);
            g2.fillRoundRect(90, 12, 36, 20, 5, 5);
            g2.fillRoundRect(132, 12, 28, 20, 5, 5);
            g2.fillRoundRect(48, 40, 112, 36, 5, 5);

            g2.setColor(p.muted);
            g2.fillRoundRect(54, 18, 18, 4, 2, 2);
            g2.fillRoundRect(96, 18, 18, 4, 2, 2);
            g2.fillRoundRect(54, 48, 60, 4, 2, 2);
            g2.fillRoundRect(54, 58, 80, 4, 2, 2);

            g2.setClip(null);

            // outline
            if (selected) {
                g2.setColor(Theme.accent());
                g2.setStroke(new BasicStroke(3f));
                g2.drawRoundRect(1, 1, w, h, 12, 12);
            } else {
                g2.setColor(Theme.border());
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(1, 1, w, h, 12, 12);
            }

            // label
            g2.setFont(Theme.font(Font.BOLD, 12));
            g2.setColor(Theme.text());
            FontMetrics fm = g2.getFontMetrics();

            String label = mode.label + (selected ? "  ✓" : "");

            g2.drawString(
                    label,
                    (getWidth() - fm.stringWidth(label)) / 2,
                    h + 22
            );

            g2.dispose();
        }
    }

    /** Round colour choice for the accent colour. */
    private static class Swatch extends JComponent {

        private final Theme.Accent accent;
        private final boolean selected;
        private Runnable onClick = () -> {
        };

        Swatch(Theme.Accent accent, boolean selected) {

            this.accent = accent;
            this.selected = selected;

            setPreferredSize(new Dimension(34, 34));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setToolTipText(accent.label);

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        void setOnClick(Runnable r) {
            onClick = r;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            if (selected) {
                g2.setColor(Theme.text());
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
            }

            g2.setColor(accent.color);
            g2.fillOval(5, 5, getWidth() - 10, getHeight() - 10);

            if (selected) {
                g2.setColor(Theme.onColor(accent.color));
                g2.setStroke(new BasicStroke(2f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                g2.drawLine(cx - 4, cy, cx - 1, cy + 3);
                g2.drawLine(cx - 1, cy + 3, cx + 4, cy - 3);
            }

            g2.dispose();
        }
    }

    /** Bar showing the 60 / 30 / 10 split of the current theme. */
    private static class RatioBar extends JComponent {

        RatioBar() {
            setPreferredSize(new Dimension(360, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            int w = getWidth();
            int h = getHeight();

            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, 10, 10));

            int w60 = Math.round(w * 0.6f);
            int w30 = Math.round(w * 0.3f);

            g2.setColor(Theme.bg());
            g2.fillRect(0, 0, w60, h);
            g2.setColor(Theme.secondary());
            g2.fillRect(w60, 0, w30, h);
            g2.setColor(Theme.accent());
            g2.fillRect(w60 + w30, 0, w - w60 - w30, h);

            g2.setFont(Theme.font(Font.BOLD, 11));
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (h + fm.getAscent() - fm.getDescent()) / 2;

            g2.setColor(Theme.text());
            g2.drawString("60%", 12, baseline);
            g2.setColor(Theme.onSecondary());
            g2.drawString("30%", w60 + 12, baseline);
            g2.setColor(Theme.onAccent());
            g2.drawString("10%", w60 + w30 + 8, baseline);

            g2.setClip(null);
            g2.setColor(Theme.border());
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);

            g2.dispose();
        }
    }
}
