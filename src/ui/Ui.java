package src.ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import src.util.Dates;
import src.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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
            this(layout, 18, true);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            int w = getWidth() - 1;
            int h = getHeight() - 4;
            boolean dark = Theme.isDark();

            // soft shadow under the glass
            for (int i = 3; i >= 1; i--) {
                g2.setColor(new Color(0, 0, 0, (dark ? 26 : 9) * (4 - i) / 2));
                g2.fillRoundRect(i - 1, i + 1, w - 2 * (i - 1), h, arc, arc);
            }

            // frosted body: translucent, lighter at the top
            Color top = Theme.alpha(Theme.card(), dark ? 175 : 205);
            Color bottom = Theme.alpha(Theme.card(), dark ? 135 : 150);
            g2.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
            g2.fillRoundRect(0, 0, w, h, arc, arc);

            // light sheen across the upper part, like a reflection on glass
            Shape clip = g2.getClip();
            g2.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, arc, arc));
            g2.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, dark ? 22 : 90),
                    0, Math.min(h, 90), new Color(255, 255, 255, 0)));
            g2.fillRect(0, 0, w, Math.min(h, 90));
            g2.setClip(clip);

            // thin bright edge, brighter on top than at the bottom
            g2.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, dark ? 80 : 230),
                    0, h, Theme.alpha(Theme.border(), dark ? 160 : 190)));
            g2.drawRoundRect(0, 0, w, h, arc, arc);

            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Insets getInsets() {
            Insets in = super.getInsets();
            return new Insets(in.top, in.left, in.bottom + 4, in.right);
        }
    }

    /** The colorful, soft background that the glass cards sit on. It follows the accent color. */
    public static void paintBackdrop(Graphics2D g, int w, int h) {

        quality(g);
        g.setColor(Theme.bg());
        g.fillRect(0, 0, w, h);

        boolean dark = Theme.isDark();
        Color a = Theme.accent();
        Color b = Theme.mix(a, dark ? new Color(120, 90, 255) : new Color(255, 140, 200), 0.55f);

        blob(g, w, h, w * 0.08f, h * 0.02f, Math.max(w, h) * 0.55f, Theme.alpha(a, dark ? 70 : 62));
        blob(g, w, h, w * 0.95f, h * 0.30f, Math.max(w, h) * 0.50f, Theme.alpha(b, dark ? 55 : 48));
        blob(g, w, h, w * 0.45f, h * 1.05f, Math.max(w, h) * 0.55f, Theme.alpha(a, dark ? 48 : 40));
    }

    private static void blob(Graphics2D g, int w, int h, float cx, float cy, float r, Color c) {

        g.setPaint(new java.awt.RadialGradientPaint(cx, cy, r, new float[]{0f, 1f},
                new Color[]{c, Theme.alpha(c, 0)}));
        g.fillRect(0, 0, w, h);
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

        /** One clean line of text; disabled buttons are simply faded (no embossed shadow). */
        @Override
        protected void paintText(Graphics g, AbstractButton b, Rectangle textRect, String text) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            g2.setFont(b.getFont());

            Color color = b.getForeground();

            if (!b.isEnabled()) {
                color = Theme.alpha(color, 120);
            }

            g2.setColor(color);

            FontMetrics fm = g2.getFontMetrics();

            g2.drawString(text, textRect.x, textRect.y + fm.getAscent());
            g2.dispose();
        }
    }

    // =====================================================
    // QUANTITY SPINNER  (same look as the other inputs)
    // =====================================================

    public static class QuantitySpinner extends JSpinner {

        public QuantitySpinner(SpinnerNumberModel model) {

            super(model);

            setUI(new FlatSpinnerUI());
            setBorder(BorderFactory.createLineBorder(Theme.border(), 1));
            setPreferredSize(new Dimension(86, 36));
        }

        @Override
        protected JComponent createEditor(SpinnerModel model) {

            JComponent editor = super.createEditor(model);

            if (editor instanceof JSpinner.DefaultEditor) {

                JTextField field = ((JSpinner.DefaultEditor) editor).getTextField();

                styleField(field);
                field.setBorder(new EmptyBorder(4, 6, 4, 6));
                field.setHorizontalAlignment(SwingConstants.CENTER);
            }

            editor.setBorder(BorderFactory.createEmptyBorder());

            return editor;
        }
    }

    private static class FlatSpinnerUI extends javax.swing.plaf.basic.BasicSpinnerUI {

        private Component arrow(boolean up) {

            JButton b = new JButton() {

                @Override
                protected void paintComponent(Graphics g) {

                    Graphics2D g2 = (Graphics2D) g.create();
                    quality(g2);

                    g2.setColor(getModel().isPressed()
                            ? Theme.mix(Theme.control(), Theme.text(), 0.15f)
                            : Theme.control());
                    g2.fillRect(0, 0, getWidth(), getHeight());

                    int cx = getWidth() / 2;
                    int cy = getHeight() / 2;

                    Path2D tri = new Path2D.Double();

                    if (up) {
                        tri.moveTo(cx - 3.5, cy + 2);
                        tri.lineTo(cx + 3.5, cy + 2);
                        tri.lineTo(cx, cy - 2.5);
                    } else {
                        tri.moveTo(cx - 3.5, cy - 2);
                        tri.lineTo(cx + 3.5, cy - 2);
                        tri.lineTo(cx, cy + 2.5);
                    }

                    tri.closePath();

                    g2.setColor(isEnabled() ? Theme.text() : Theme.muted());
                    g2.fill(tri);
                    g2.dispose();
                }
            };

            b.setBorder(BorderFactory.createEmptyBorder());
            b.setFocusPainted(false);
            b.setContentAreaFilled(false);
            b.setPreferredSize(new Dimension(20, 18));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));

            return b;
        }

        @Override
        protected Component createNextButton() {
            Component c = arrow(true);
            c.setName("Spinner.nextButton");
            installNextButtonListeners(c);
            return c;
        }

        @Override
        protected Component createPreviousButton() {
            Component c = arrow(false);
            c.setName("Spinner.previousButton");
            installPreviousButtonListeners(c);
            return c;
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
        styleScroll(scroll, Theme.card());
    }

    /** Same look, for a scroll area that sits on a different background colour. */
    public static void styleScroll(JScrollPane scroll, Color background) {

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(background);
        scroll.setBackground(background);

        for (JScrollBar bar : new JScrollBar[]{
                scroll.getVerticalScrollBar(),
                scroll.getHorizontalScrollBar()}) {

            bar.setUI(new SlimScrollBarUI(background));
            bar.setPreferredSize(new Dimension(10, 10));
            bar.setUnitIncrement(16);
        }
    }

    private static class SlimScrollBarUI extends BasicScrollBarUI {

        private final Color track;

        SlimScrollBarUI(Color track) {
            this.track = track;
        }

        @Override
        protected void configureScrollBarColors() {
            thumbColor = Theme.mix(track, Theme.muted(), 0.45f);
            trackColor = track;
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

    /** Menu icons live in {@link Icons}; kept as a short name for menu code. */
    public static final class NavIcon {

        public static final Icons.Kind NONE = Icons.Kind.NONE;
        public static final Icons.Kind DASHBOARD = Icons.Kind.DASHBOARD;
        public static final Icons.Kind SALES = Icons.Kind.SALES;
        public static final Icons.Kind INVENTORY = Icons.Kind.INVENTORY;
        public static final Icons.Kind REPORTS = Icons.Kind.REPORTS;
        public static final Icons.Kind SETTINGS = Icons.Kind.SETTINGS;

        private NavIcon() {
        }
    }

    /**
     * One row of the sidebar. Three looks, one component:
     *  - a page link (selected = accent colour)
     *  - a section heading with an icon and an open / closed arrow
     *  - an indented page link inside an open section (no icon)
     */
    public static class NavItem extends JComponent {

        private final String text;
        private final Icons.Kind icon;
        private boolean active = false;
        private boolean hover = false;
        private boolean sectionActive = false;
        private Boolean expanded = null;          // null = not a section heading
        private Runnable onClick = () -> {
        };

        public NavItem(String text, Icons.Kind icon) {

            this.text = text;
            this.icon = icon;

            int height = icon == Icons.Kind.NONE ? 34 : 44;

            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(100, height));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
            setMinimumSize(new Dimension(50, height));
            setToolTipText(text);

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

        /** Makes this a section heading; the arrow shows whether it is open. */
        public void setExpanded(boolean value) {
            this.expanded = value;
            repaint();
        }

        /** Marks a section heading whose page is the one currently open. */
        public void setSectionActive(boolean value) {
            this.sectionActive = value;
            repaint();
        }

        public void setOnClick(Runnable action) {
            this.onClick = action;
        }

        public boolean isActive() {
            return active;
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
                } else if (sectionActive && !Boolean.TRUE.equals(expanded)) {
                    g2.setColor(Theme.mix(Theme.secondary(), Theme.onSecondary(), 0.06f));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                }
                fore = Theme.onSecondary();
            }

            int cy = getHeight() / 2;
            boolean hasIcon = icon != Icons.Kind.NONE;
            int textX = hasIcon ? 46 : 14;

            if (hasIcon) {
                Icons.draw(g2, icon, 16, cy - 9, 18, fore);
            }

            boolean heading = expanded != null;

            g2.setFont(Theme.font(hasIcon ? Font.BOLD : Font.PLAIN, hasIcon ? 13 : 13));

            FontMetrics fm = g2.getFontMetrics();

            // Section headings keep a little room on the right for the arrow
            String shown = clip(text, fm, getWidth() - textX - (heading ? 34 : 10));

            g2.setColor(fore);
            g2.drawString(shown, textX, cy + (fm.getAscent() - fm.getDescent()) / 2);

            if (heading) {
                drawArrow(g2, getWidth() - 20, cy, expanded, fore);
            }

            g2.dispose();
        }

        private static String clip(String text, FontMetrics fm, int width) {

            if (fm.stringWidth(text) <= width) {
                return text;
            }

            String t = text;

            while (t.length() > 1 && fm.stringWidth(t + "…") > width) {
                t = t.substring(0, t.length() - 1);
            }

            return t + "…";
        }

        private static void drawArrow(Graphics2D g2, int x, int cy, boolean open, Color color) {

            g2.setColor(Theme.alpha(color, 200));
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            if (open) {
                g2.drawLine(x - 4, cy - 2, x, cy + 2);
                g2.drawLine(x, cy + 2, x + 4, cy - 2);
            } else {
                g2.drawLine(x - 2, cy - 4, x + 2, cy);
                g2.drawLine(x + 2, cy, x - 2, cy + 4);
            }
        }
    }

    // =====================================================
    // PLACEHOLDER TEXT FIELD  (recognition rather than recall)
    // =====================================================

    public static class PlaceholderField extends JTextField {

        private final String hint;

        public PlaceholderField(String hint, int columns) {
            super(columns);
            this.hint = hint;
            styleField(this);
        }

        @Override
        protected void paintComponent(Graphics g) {

            super.paintComponent(g);

            if (getText().isEmpty()) {

                Graphics2D g2 = (Graphics2D) g.create();
                quality(g2);
                g2.setColor(Theme.alpha(Theme.muted(), 190));
                g2.setFont(getFont());

                Insets in = getInsets();
                FontMetrics fm = g2.getFontMetrics();

                g2.drawString(hint, in.left,
                        (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    public static JTextField dateField(String hint) {
        PlaceholderField f = new PlaceholderField(hint, 9);
        f.setPreferredSize(new Dimension(118, 36));
        return f;
    }

    // =====================================================
    // FORM FIELD (caption above a control)
    // =====================================================

    public static JPanel field(String caption, JComponent control) {

        JPanel p = column();

        p.add(caption(caption, Theme.muted()));
        p.add(Box.createVerticalStrut(5));

        control.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (control instanceof JTextField || control instanceof JComboBox) {
            control.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            control.setPreferredSize(new Dimension(control.getPreferredSize().width, 38));
        }

        p.add(control);

        return p;
    }

    public static <T> JComboBox<T> combo(T[] items) {
        JComboBox<T> c = new JComboBox<>(items);
        styleCombo(c);
        c.setPreferredSize(new Dimension(160, 36));
        return c;
    }

    public static JButton button(String text, ButtonKind kind) {
        return new RoundedButton(text, kind);
    }

    /** Left group + right group on one line. */
    public static JPanel toolbar(JComponent left, JComponent right) {

        JPanel bar = panel(new BorderLayout(12, 0));

        if (left != null) bar.add(left, BorderLayout.WEST);
        if (right != null) bar.add(right, BorderLayout.EAST);

        return bar;
    }

    /** Controls side by side; they continue on a second line when the window is narrow. */
    public static JPanel row(int gap, Component... parts) {

        JPanel p = panel(new WrapLayout(FlowLayout.LEFT, gap, 3));

        for (Component c : parts) {
            p.add(c);
        }

        p.addComponentListener(new java.awt.event.ComponentAdapter() {

            private int lastWidth = -1;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {

                if (p.getWidth() != lastWidth) {
                    lastWidth = p.getWidth();
                    p.revalidate();
                }
            }
        });

        return p;
    }

    /** A flow layout that starts a new line instead of cutting controls off. */
    public static class WrapLayout extends FlowLayout {

        public WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return size(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {

            Dimension d = size(target, false);
            d.width -= getHgap() + 1;

            return d;
        }

        private Dimension size(Container target, boolean preferred) {

            synchronized (target.getTreeLock()) {

                Container widthSource = target;

                while (widthSource.getWidth() == 0 && widthSource.getParent() != null) {
                    widthSource = widthSource.getParent();
                }

                int targetWidth = widthSource.getWidth() == 0 ? Integer.MAX_VALUE : widthSource.getWidth();

                Insets insets = target.getInsets();
                int sideSpace = insets.left + insets.right + getHgap() * 2;
                int maxWidth = targetWidth - sideSpace;

                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;

                for (int i = 0; i < target.getComponentCount(); i++) {

                    Component c = target.getComponent(i);

                    if (!c.isVisible()) {
                        continue;
                    }

                    Dimension d = preferred ? c.getPreferredSize() : c.getMinimumSize();

                    if (rowWidth > 0 && rowWidth + getHgap() + d.width > maxWidth) {
                        addRow(dim, rowWidth, rowHeight);
                        rowWidth = 0;
                        rowHeight = 0;
                    }

                    rowWidth += (rowWidth == 0 ? 0 : getHgap()) + d.width;
                    rowHeight = Math.max(rowHeight, d.height);
                }

                addRow(dim, rowWidth, rowHeight);

                dim.width += sideSpace;
                dim.height += insets.top + insets.bottom + getVgap() * 2;

                return dim;
            }
        }

        private void addRow(Dimension dim, int rowWidth, int rowHeight) {

            dim.width = Math.max(dim.width, rowWidth);

            if (dim.height > 0) {
                dim.height += getVgap();
            }

            dim.height += rowHeight;
        }
    }

    // =====================================================
    // STATUS VALUE  (dot + text inside tables)
    // =====================================================

    public enum Level {
        OK, WARN, BAD, NEUTRAL
    }

    public static final class Status implements Comparable<Status> {

        public final String label;
        public final Level level;

        public Status(String label, Level level) {
            this.label = label;
            this.level = level;
        }

        @Override
        public int compareTo(Status o) {
            return label.compareTo(o.label);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static Color levelColor(Level level) {
        switch (level) {
            case OK: return Theme.statusOk();
            case WARN: return Theme.statusWarn();
            case BAD: return Theme.statusBad();
            default: return Theme.muted();
        }
    }

    // =====================================================
    // DATA TABLE
    //
    // One table look for every screen: same header, padding,
    // stripes, selection colour and empty message.
    // =====================================================

    public static class DataTable extends JTable {

        private static final int PAD = 12;

        private final DefaultTableModel dataModel;
        private final TableRowSorter<DefaultTableModel> sorter;
        private final int[] align;
        private String emptyMessage = "Nothing to show yet.";

        public DataTable(String[] columns, int[] align) {

            this(new DefaultTableModel(columns, 0) {

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }

                @Override
                public Class<?> getColumnClass(int column) {

                    // lets numbers and dates sort as numbers and dates
                    for (int r = 0; r < getRowCount(); r++) {
                        Object v = getValueAt(r, column);
                        if (v != null) {
                            return v.getClass();
                        }
                    }

                    return Object.class;
                }
            }, align);
        }

        private DataTable(DefaultTableModel model, int[] align) {

            super(model);

            this.dataModel = model;
            this.align = align;

            sorter = new TableRowSorter<>(model);
            setRowSorter(sorter);

            setFont(Theme.font(Font.PLAIN, 12));
            setRowHeight(Theme.density().rowHeight);
            setForeground(Theme.text());
            setBackground(Theme.card());
            setSelectionBackground(Theme.accentSoft());
            setSelectionForeground(Theme.text());
            setGridColor(Theme.border());
            setShowVerticalLines(false);
            setShowHorizontalLines(true);
            setIntercellSpacing(new Dimension(0, 1));
            setFillsViewportHeight(true);
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

            getTableHeader().setReorderingAllowed(false);
            getTableHeader().setBackground(Theme.secondary());
            getTableHeader().setForeground(Theme.onSecondary());
            getTableHeader().setBorder(BorderFactory.createEmptyBorder());
            getTableHeader().setPreferredSize(new Dimension(0, 38));

            for (int i = 0; i < getColumnCount(); i++) {

                int a = i < align.length ? align[i] : SwingConstants.LEFT;

                getColumnModel().getColumn(i).setHeaderRenderer(new HeaderRenderer(a));
                getColumnModel().getColumn(i).setCellRenderer(new CellRenderer(a));
            }
        }

        public void setEmptyMessage(String message) {
            this.emptyMessage = message;
        }

        public void setWidths(int... widths) {
            for (int i = 0; i < widths.length && i < getColumnCount(); i++) {
                getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            }
        }

        /** Replaces all rows; keeps the selected row if it is still there. */
        public void setRows(List<Object[]> rows) {

            dataModel.setRowCount(0);

            for (Object[] r : rows) {
                dataModel.addRow(r);
            }
        }

        /** Hides a column (its data stays available through valueAt, e.g. an id). */
        public void hideColumn(int modelColumn) {

            int view = convertColumnIndexToView(modelColumn);

            if (view >= 0) {
                getColumnModel().removeColumn(getColumnModel().getColumn(view));
            }
        }

        /** Shows only rows that contain the text in any column (empty text = all rows). */
        public void filterText(String text) {

            if (text == null || text.trim().isEmpty()) {
                sorter.setRowFilter(null);
            } else {
                sorter.setRowFilter(RowFilter.regexFilter(
                        "(?i)" + java.util.regex.Pattern.quote(text.trim())));
            }
        }

        public Object valueAt(int viewRow, int modelColumn) {
            return dataModel.getValueAt(convertRowIndexToModel(viewRow), modelColumn);
        }

        /** Value in the given model column of the selected row, or null. */
        public Object selectedValue(int modelColumn) {

            int row = getSelectedRow();

            return row < 0 ? null : valueAt(row, modelColumn);
        }

        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {

            Component c = super.prepareRenderer(renderer, row, column);

            if (!isRowSelected(row)) {
                c.setBackground(row % 2 == 0 ? Theme.card() : Theme.stripe());
            }

            return c;
        }

        @Override
        protected void paintComponent(Graphics g) {

            super.paintComponent(g);

            if (getRowCount() == 0) {

                Graphics2D g2 = (Graphics2D) g.create();
                quality(g2);
                g2.setColor(Theme.muted());
                g2.setFont(Theme.font(Font.PLAIN, 13));

                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(emptyMessage,
                        (getWidth() - fm.stringWidth(emptyMessage)) / 2,
                        Math.max(60, getHeight() / 3));
                g2.dispose();
            }
        }

        private class CellRenderer extends DefaultTableCellRenderer {

            private final int alignment;

            CellRenderer(int alignment) {
                this.alignment = alignment;
            }

            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected,
                    boolean hasFocus, int row, int column) {

                String text;
                Icon icon = null;

                if (value instanceof BigDecimal) {
                    text = Money.format((BigDecimal) value);
                } else if (value instanceof LocalDateTime) {
                    text = Dates.format((LocalDateTime) value);
                } else if (value instanceof LocalDate) {
                    text = Dates.format((LocalDate) value);
                } else if (value instanceof Status) {
                    Status s = (Status) value;
                    text = s.label;
                    icon = new DotIcon(levelColor(s.level));
                } else {
                    text = value == null ? "" : value.toString();
                }

                super.getTableCellRendererComponent(table, text, isSelected, false, row, column);

                setIcon(icon);
                setIconTextGap(8);
                setHorizontalAlignment(alignment);
                setBorder(new EmptyBorder(0, PAD, 0, PAD));

                return this;
            }
        }

        private class HeaderRenderer extends DefaultTableCellRenderer {

            private final int alignment;

            HeaderRenderer(int alignment) {
                this.alignment = alignment;
            }

            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected,
                    boolean hasFocus, int row, int column) {

                super.getTableCellRendererComponent(table, value, false, false, row, column);

                String text = String.valueOf(value);
                int modelColumn = table.convertColumnIndexToModel(column);

                for (RowSorter.SortKey key : sorter.getSortKeys()) {
                    if (key.getColumn() == modelColumn) {
                        if (key.getSortOrder() == SortOrder.ASCENDING) text += "  ▲";
                        else if (key.getSortOrder() == SortOrder.DESCENDING) text += "  ▼";
                    }
                }

                setText(text);
                setIcon(null);
                setOpaque(true);
                setBackground(Theme.secondary());
                setForeground(Theme.onSecondary());
                setFont(Theme.font(Font.BOLD, 11));
                setHorizontalAlignment(alignment);
                setBorder(new EmptyBorder(8, PAD, 8, PAD));

                return this;
            }
        }
    }

    private static class DotIcon implements Icon {

        private final Color color;

        DotIcon(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);
            g2.setColor(color);
            g2.fillOval(x, y + 1, 9, 9);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 9;
        }

        @Override
        public int getIconHeight() {
            return 11;
        }
    }

    /** A bordered scroll pane around a table. */
    public static JScrollPane tableScroll(JTable table) {

        JScrollPane scroll = new JScrollPane(table);
        styleScroll(scroll);
        scroll.setBorder(new LineBorder(Theme.border(), 1));

        return scroll;
    }

    // =====================================================
    // SEGMENTED CHOICE  (Daily | Weekly | Monthly)
    // =====================================================

    public static class Segmented<T> extends JComponent {

        private final T[] options;
        private final int segW;
        private final int segH = 34;
        private T selected;
        private final Consumer<T> onPick;

        public Segmented(T[] options, T selected, int segmentWidth, Consumer<T> onPick) {

            this.options = options;
            this.selected = selected;
            this.segW = segmentWidth;
            this.onPick = onPick;

            setPreferredSize(new Dimension(segW * options.length, segH));
            setMinimumSize(getPreferredSize());
            setMaximumSize(getPreferredSize());
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseClicked(MouseEvent e) {

                    int i = Math.min(options.length - 1, Math.max(0, e.getX() / segW));

                    if (!options[i].equals(Segmented.this.selected)) {
                        Segmented.this.selected = options[i];
                        repaint();
                        Segmented.this.onPick.accept(options[i]);
                    }
                }
            });
        }

        public T getSelected() {
            return selected;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            g2.setColor(Theme.control());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);

            g2.setFont(Theme.font(Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();

            for (int i = 0; i < options.length; i++) {

                boolean on = options[i].equals(selected);

                if (on) {
                    g2.setColor(Theme.text());
                    g2.fillRoundRect(i * segW + 3, 3, segW - 6, segH - 6, 9, 9);
                }

                g2.setColor(on ? Theme.card() : Theme.text());

                String label = options[i].toString();

                g2.drawString(label,
                        i * segW + (segW - fm.stringWidth(label)) / 2,
                        (segH + fm.getAscent() - fm.getDescent()) / 2);
            }

            g2.dispose();
        }
    }

    // =====================================================
    // BAR CHART  (sales trend)
    // =====================================================

    public static class TrendChart extends JComponent {

        private List<String> labels = new ArrayList<>();
        private List<BigDecimal> values = new ArrayList<>();
        private List<String> tips = new ArrayList<>();
        private int hover = -1;
        private String emptyMessage = "No sales in this period yet.";

        public TrendChart() {

            setPreferredSize(new Dimension(400, 230));
            setMinimumSize(new Dimension(200, 150));

            addMouseMotionListener(new MouseMotionAdapter() {

                @Override
                public void mouseMoved(MouseEvent e) {
                    int i = barAt(e.getX());
                    if (i != hover) {
                        hover = i;
                        setToolTipText(i >= 0 && i < tips.size() ? tips.get(i) : null);
                        repaint();
                    }
                }
            });

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = -1;
                    repaint();
                }
            });

            ToolTipManager.sharedInstance().registerComponent(this);
        }

        public void setData(List<String> labels, List<BigDecimal> values, List<String> tips) {
            this.labels = labels;
            this.values = values;
            this.tips = tips;
            this.hover = -1;
            repaint();
        }

        private static final int LEFT = 62;
        private static final int BOTTOM = 28;
        private static final int TOP = 12;

        private int barAt(int x) {

            int n = values.size();

            if (n == 0) return -1;

            double slot = (getWidth() - LEFT - 8) / (double) n;
            int i = (int) ((x - LEFT) / slot);

            return i >= 0 && i < n ? i : -1;
        }

        private static String compact(BigDecimal v) {

            double d = v.doubleValue();

            if (d >= 1_000_000) return String.format("%.1fM", d / 1_000_000);
            if (d >= 10_000) return String.format("%.0fK", d / 1_000);
            if (d >= 1_000) return String.format("%.1fK", d / 1_000);

            return String.format("%.0f", d);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            quality(g2);

            int w = getWidth();
            int h = getHeight();
            int plotH = h - BOTTOM - TOP;
            int plotW = w - LEFT - 8;

            BigDecimal max = BigDecimal.ZERO;
            for (BigDecimal v : values) {
                if (v.compareTo(max) > 0) max = v;
            }

            if (values.isEmpty() || max.signum() == 0) {

                g2.setColor(Theme.muted());
                g2.setFont(Theme.font(Font.PLAIN, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(emptyMessage, (w - fm.stringWidth(emptyMessage)) / 2, h / 2);
                g2.dispose();
                return;
            }

            // nice round top of the scale
            double top = niceMax(max.doubleValue());

            g2.setFont(Theme.font(Font.PLAIN, 10));
            FontMetrics fm = g2.getFontMetrics();

            for (int i = 0; i <= 4; i++) {

                int y = TOP + plotH - (int) (plotH * i / 4.0);

                g2.setColor(i == 0 ? Theme.muted() : Theme.border());
                g2.drawLine(LEFT, y, w - 8, y);

                String label = "₱" + compact(BigDecimal.valueOf(top * i / 4.0));
                g2.setColor(Theme.muted());
                g2.drawString(label, LEFT - 8 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
            }

            int n = values.size();
            double slot = plotW / (double) n;
            int barW = (int) Math.max(6, Math.min(46, slot * 0.58));
            int labelEvery = (int) Math.ceil(fm.stringWidth("Mmm 00") * 1.25 / slot);

            for (int i = 0; i < n; i++) {

                int bh = (int) Math.round(plotH * values.get(i).doubleValue() / top);
                int x = LEFT + (int) (i * slot + (slot - barW) / 2);
                int y = TOP + plotH - bh;

                boolean latest = i == n - 1;

                Color c = latest
                        ? Theme.accent()
                        : Theme.mix(Theme.control(), Theme.muted(), 0.55f);

                if (i == hover) {
                    c = latest ? Theme.accentHover() : Theme.mix(Theme.control(), Theme.text(), 0.45f);
                }

                if (bh > 0) {
                    g2.setColor(c);
                    g2.fillRoundRect(x, y, barW, bh + 4, 6, 6);
                    g2.setColor(Theme.card());
                    g2.fillRect(x - 1, TOP + plotH, barW + 2, 6);   // square off the bar bottom
                    g2.setColor(Theme.muted());
                    g2.drawLine(LEFT, TOP + plotH, w - 8, TOP + plotH);
                }

                if (i % Math.max(1, labelEvery) == 0 || latest && labelEvery <= 1) {
                    String label = labels.get(i);
                    g2.setColor(i == hover ? Theme.text() : Theme.muted());
                    g2.drawString(label, x + barW / 2 - fm.stringWidth(label) / 2,
                            TOP + plotH + 16);
                }
            }

            g2.dispose();
        }

        private static double niceMax(double v) {

            double exp = Math.pow(10, Math.floor(Math.log10(v)));
            double f = v / exp;

            double nice = f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10;

            return nice * exp;
        }
    }

    // =====================================================
    // METRIC (caption + big number)
    // =====================================================

    public static class Metric extends JPanel {

        private final JLabel value = new JLabel("-");
        private final JLabel hint = new JLabel(" ");

        public Metric(String caption) {

            super(null);
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

            value.setFont(Theme.font(Font.BOLD, 22));
            value.setForeground(Theme.text());
            value.setAlignmentX(Component.LEFT_ALIGNMENT);

            hint.setFont(Theme.font(Font.PLAIN, 11));
            hint.setForeground(Theme.muted());
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);

            add(caption(caption, Theme.muted()));
            add(Box.createVerticalStrut(6));
            add(value);
            add(Box.createVerticalStrut(3));
            add(hint);
        }

        public Metric set(String text, String hintText) {
            value.setText(text);
            hint.setText(hintText == null || hintText.isEmpty() ? " " : hintText);
            return this;
        }

        public Metric set(String text) {
            return set(text, null);
        }
    }

    // =====================================================
    // SCROLLABLE PAGE BODY (width follows the window)
    // =====================================================

    public static class ScrollPanel extends JPanel implements Scrollable {

        public ScrollPanel(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return 96;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** Puts a body in a scroll pane that blends into the page background. */
    public static JScrollPane scrollBody(JComponent body) {

        JScrollPane scroll = new JScrollPane(
                body,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        styleScroll(scroll, Theme.bg());
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);

        return scroll;
    }
}
