package src.ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;

/**
 * Small, theme-aware Swing building blocks (all plain Java 2D, no images).
 * Every component reads its colours from {@link Theme} when it paints.
 */
public final class Ui {

    private Ui() {
    }

    private static void quality(Graphics2D g2) {
        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );
        g2.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );
        g2.setRenderingHint(
                RenderingHints.KEY_STROKE_CONTROL,
                RenderingHints.VALUE_STROKE_PURE
        );
    }

    // =====================================================
    // SIMPLE FACTORIES
    // =====================================================

    /** A transparent panel (so a Card behind it shows through). */
    public static JPanel panel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    public static JPanel column() {
        JPanel p = panel(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    /** Small all-caps caption used above inputs and for section headings. */
    public static JLabel caption(String text, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 10));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    public static JLabel label(String text, int style, float size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(style, size));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // =====================================================
    // CARD (rounded panel)
    // =====================================================

    public static class Card extends JPanel {

        private final int arc;
        private final boolean glass;

        public Card(LayoutManager layout, int arc, boolean glass) {
            super(layout);
            this.arc = arc;
            this.glass = glass;
            setOpaque(false);
        }

        public Card(LayoutManager layout) {
            this(layout, 16, false);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            int w = getWidth() - 1;
            int h = getHeight() - 1;

            Color fill = glass
                    ? Theme.alpha(Theme.card(), Theme.isDark() ? 228 : 236)
                    : Theme.card();

            g2.setColor(fill);
            g2.fillRoundRect(0, 0, w, h, arc, arc);

            g2.setColor(Theme.border());
            g2.drawRoundRect(0, 0, w, h, arc, arc);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================
    // BUTTONS
    // =====================================================

    public enum ButtonKind {
        /** The 10% accent colour: important actions only. */
        PRIMARY,
        /** Quiet button built from the neutral control colour. */
        SECONDARY
    }

    public static class RoundedButton extends JButton {

        private final ButtonKind kind;
        private boolean hover = false;

        public RoundedButton(String text, ButtonKind kind) {

            super(text);

            this.kind = kind;

            setFont(Theme.font(Font.BOLD, 11));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 16, 10, 16));

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            Color fill;
            Color textColor;

            if (kind == ButtonKind.PRIMARY) {
                fill = hover ? Theme.accentHover() : Theme.accent();
                textColor = Theme.onAccent();
            } else {
                fill = hover
                        ? Theme.mix(Theme.control(), Theme.text(), 0.10f)
                        : Theme.control();
                textColor = Theme.text();
            }

            if (!isEnabled()) {
                fill = Theme.mix(fill, Theme.card(), 0.55f);
            }

            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);

            setForeground(textColor);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================
    // FLAT BUTTON LOOK FOR STANDARD DIALOGS
    //
    // Installed through UIManager ("ButtonUI"), so the buttons in
    // JOptionPane dialogs (OK, Yes, No ...) follow the theme too.
    // The dialog's default button uses the accent colour.
    // =====================================================

    public static class FlatButtonUI extends BasicButtonUI {

        public static ComponentUI createUI(JComponent c) {
            return new FlatButtonUI();
        }

        @Override
        public void update(Graphics g, JComponent c) {

            AbstractButton b = (AbstractButton) c;

            boolean primary = b instanceof JButton
                    && ((JButton) b).isDefaultButton();

            if (b.isContentAreaFilled()) {

                Graphics2D g2 = (Graphics2D) g.create();
                quality(g2);

                Color fill = primary ? Theme.accent() : Theme.control();

                if (b.getModel().isRollover()) {
                    fill = primary
                            ? Theme.accentHover()
                            : Theme.mix(fill, Theme.text(), 0.10f);
                }

                if (b.getModel().isPressed()) {
                    fill = Theme.mix(fill, Theme.text(), 0.18f);
                }

                g2.setColor(fill);
                g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 10, 10);
                g2.dispose();

                b.setForeground(primary ? Theme.onAccent() : Theme.text());
            }

            paint(g, c);
        }

        @Override
        protected void paintFocus(
                Graphics g, AbstractButton b,
                Rectangle viewRect, Rectangle textRect, Rectangle iconRect
        ) {
            // no dotted focus rectangle
        }
    }

    // =====================================================
    // TEXT FIELD STYLE
    // =====================================================

    public static void styleField(JTextField field) {

        field.setFont(Theme.font(Font.PLAIN, 13));
        field.setForeground(Theme.text());
        field.setBackground(Theme.bg());
        field.setCaretColor(Theme.text());
        field.setSelectionColor(Theme.accent());
        field.setSelectedTextColor(Theme.onAccent());
        field.setOpaque(true);

        field.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.border(), 1),
                        new EmptyBorder(7, 10, 7, 10)
                )
        );
    }

    // =====================================================
    // COMBO BOX STYLE
    // =====================================================

    public static void styleCombo(JComboBox<?> combo) {

        combo.setUI(new FlatComboUI());
        combo.setFont(Theme.font(Font.PLAIN, 12));
        combo.setBackground(Theme.bg());
        combo.setForeground(Theme.text());
        combo.setOpaque(true);
        combo.setBorder(BorderFactory.createLineBorder(Theme.border(), 1));

        combo.setRenderer(new DefaultListCellRenderer() {

            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus
            ) {

                super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus
                );

                setBorder(new EmptyBorder(5, 10, 5, 10));
                setFont(Theme.font(Font.PLAIN, 12));

                if (index < 0) {
                    // the closed box itself
                    setBackground(Theme.bg());
                    setForeground(Theme.text());
                } else if (isSelected) {
                    setBackground(Theme.accent());
                    setForeground(Theme.onAccent());
                } else {
                    setBackground(Theme.card());
                    setForeground(Theme.text());
                }

                return this;
            }
        });
    }

    private static class FlatComboUI extends BasicComboBoxUI {

        @Override
        protected JButton createArrowButton() {

            JButton button = new JButton() {

                @Override
                protected void paintComponent(Graphics g) {

                    Graphics2D g2 = (Graphics2D) g.create();
                    quality(g2);

                    g2.setColor(Theme.control());
                    g2.fillRect(0, 0, getWidth(), getHeight());

                    int cx = getWidth() / 2;
                    int cy = getHeight() / 2;

                    Path2D arrow = new Path2D.Double();
                    arrow.moveTo(cx - 4, cy - 2);
                    arrow.lineTo(cx + 4, cy - 2);
                    arrow.lineTo(cx, cy + 3);
                    arrow.closePath();

                    g2.setColor(Theme.text());
                    g2.fill(arrow);

                    g2.dispose();
                }
            };

            button.setBorder(BorderFactory.createEmptyBorder());
            button.setContentAreaFilled(false);
            button.setFocusPainted(false);
            button.setPreferredSize(new Dimension(28, 28));

            return button;
        }

        @Override
        public void paintCurrentValueBackground(
                Graphics g, Rectangle bounds, boolean hasFocus
        ) {
            g.setColor(Theme.bg());
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override
        protected ComboPopup createPopup() {

            BasicComboPopup popup = new BasicComboPopup(comboBox);

            popup.setBorder(
                    BorderFactory.createLineBorder(Theme.border(), 1)
            );

            return popup;
        }
    }

    // =====================================================
    // SCROLL PANE / SCROLL BAR STYLE
    // =====================================================

    public static void styleScroll(JScrollPane scroll) {

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.card());
        scroll.setBackground(Theme.card());

        for (JScrollBar bar : new JScrollBar[]{
                scroll.getVerticalScrollBar(),
                scroll.getHorizontalScrollBar()}) {

            bar.setUI(new SlimScrollBarUI());
            bar.setPreferredSize(new Dimension(10, 10));
            bar.setUnitIncrement(16);
        }
    }

    private static class SlimScrollBarUI extends BasicScrollBarUI {

        @Override
        protected void configureScrollBarColors() {
            thumbColor = Theme.mix(Theme.border(), Theme.muted(), 0.45f);
            trackColor = Theme.card();
        }

        private JButton none() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return none();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return none();
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(trackColor);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {

            if (r.isEmpty()) {
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            g2.setColor(thumbColor);
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);

            g2.dispose();
        }
    }

    // =====================================================
    // CHECK BOX
    // =====================================================

    public static JCheckBox checkBox(String text) {

        JCheckBox box = new JCheckBox(text);

        box.setOpaque(false);
        box.setFocusPainted(false);
        box.setFont(Theme.font(Font.PLAIN, 12));
        box.setForeground(Theme.muted());
        box.setCursor(new Cursor(Cursor.HAND_CURSOR));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);

        box.setIcon(new CheckIcon(false));
        box.setSelectedIcon(new CheckIcon(true));

        return box;
    }

    private static class CheckIcon implements Icon {

        private final boolean checked;

        CheckIcon(boolean checked) {
            this.checked = checked;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            if (checked) {
                g2.setColor(Theme.accent());
                g2.fillRoundRect(x, y, 16, 16, 5, 5);

                g2.setColor(Theme.onAccent());
                g2.setStroke(new BasicStroke(2f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 4, y + 8, x + 7, y + 11);
                g2.drawLine(x + 7, y + 11, x + 12, y + 5);
            } else {
                g2.setColor(Theme.bg());
                g2.fillRoundRect(x, y, 16, 16, 5, 5);
                g2.setColor(Theme.mix(Theme.border(), Theme.muted(), 0.5f));
                g2.drawRoundRect(x, y, 15, 15, 5, 5);
            }

            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }

    // =====================================================
    // SIDEBAR NAVIGATION ITEM
    // =====================================================

    public enum NavIcon {
        GRID, GEAR
    }

    public static class NavItem extends JComponent {

        private final String text;
        private final NavIcon icon;
        private boolean active = false;
        private boolean hover = false;
        private Runnable onClick = () -> {
        };

        public NavItem(String text, NavIcon icon) {

            this.text = text;
            this.icon = icon;

            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(100, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setMinimumSize(new Dimension(50, 44));

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        public void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        public void setOnClick(Runnable action) {
            this.onClick = action;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            Color fore;

            if (active) {
                g2.setColor(Theme.accent());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                fore = Theme.onAccent();
            } else {
                if (hover) {
                    g2.setColor(Theme.mix(Theme.secondary(), Theme.onSecondary(), 0.10f));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                }
                fore = Theme.onSecondary();
            }

            int cy = getHeight() / 2;

            g2.setColor(fore);
            drawIcon(g2, 16, cy - 9, 18, fore);

            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(fore);
            g2.drawString(text, 46, cy + (fm.getAscent() - fm.getDescent()) / 2);

            g2.dispose();
        }

        private void drawIcon(Graphics2D g2, int x, int y, int s, Color color) {

            g2.setColor(color);

            if (icon == NavIcon.GRID) {

                int cell = (s - 4) / 2;

                g2.fillRoundRect(x, y, cell, cell, 3, 3);
                g2.fillRoundRect(x + cell + 4, y, cell, cell, 3, 3);
                g2.fillRoundRect(x, y + cell + 4, cell, cell, 3, 3);
                g2.fillRoundRect(x + cell + 4, y + cell + 4, cell, cell, 3, 3);

            } else {

                double cx = x + s / 2.0;
                double cy = y + s / 2.0;

                Area gear = new Area(new Ellipse2D.Double(cx - s * 0.34, cy - s * 0.34, s * 0.68, s * 0.68));

                for (int i = 0; i < 8; i++) {

                    Area tooth = new Area(
                            new RoundRectangle2D.Double(cx - s * 0.10, cy - s / 2.0, s * 0.20, s * 0.30, 2, 2)
                    );

                    tooth.transform(
                            java.awt.geom.AffineTransform.getRotateInstance(
                                    Math.toRadians(i * 45), cx, cy
                            )
                    );

                    gear.add(tooth);
                }

                gear.subtract(new Area(
                        new Ellipse2D.Double(cx - s * 0.16, cy - s * 0.16, s * 0.32, s * 0.32)
                ));

                g2.fill(gear);
            }
        }
    }
}
