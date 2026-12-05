package src.ui.pages;

import src.ui.Theme;
import src.ui.Ui;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * Base of every screen: the same heading, spacing, action area and
 * status line, so all screens look and behave consistently.
 */
public abstract class Page extends JPanel {

    /** What a page may ask the main window to do. */
    public interface Nav {

        /** Opens another page, optionally handing it something to show. */
        void go(String pageId, Object argument);

        /** Rebuilds all screens (after a theme change). */
        void rebuild();

        /** Signs out and returns to the login window. */
        void logout();
    }

    protected final Nav nav;

    private final JPanel actions = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    private final JLabel status = new JLabel(" ");

    protected Page(Nav nav, String title, String subtitle) {

        super(new BorderLayout(0, 14));

        this.nav = nav;

        setBackground(Theme.bg());
        setBorder(new EmptyBorder(22, 25, 16, 25));

        JPanel titles = Ui.column();
        titles.add(Ui.label(title, Font.BOLD, 24, Theme.text()));
        titles.add(Box.createVerticalStrut(4));
        titles.add(Ui.label(subtitle, Font.PLAIN, 13, Theme.muted()));

        JPanel header = Ui.panel(new BorderLayout(12, 0));
        header.add(titles, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        status.setFont(Theme.font(Font.PLAIN, 12));
        status.setForeground(Theme.muted());

        add(header, BorderLayout.NORTH);
        add(status, BorderLayout.SOUTH);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Ui.paintBackdrop(g2, getWidth(), getHeight());
        g2.dispose();
    }

    protected void setBody(JComponent body) {
        add(body, BorderLayout.CENTER);
    }

    /** A scrolling body that is as wide as the window and starts at the top. */
    protected static JScrollPane scrollable(JComponent body) {

        Ui.ScrollPanel holder = new Ui.ScrollPanel(new BorderLayout());
        holder.add(body, BorderLayout.NORTH);

        return Ui.scrollBody(holder);
    }

    protected void addAction(JComponent button) {
        actions.add(button);
    }

    /** Short message at the bottom, e.g. "Showing 12 sales". */
    protected void setStatus(String text) {
        status.setText(text == null || text.isEmpty() ? " " : text);
    }

    /** Called every time the page is opened: reload data here. */
    public abstract void onShow();

    /** Called when another page sends something to this one (e.g. a sale to show). */
    public void open(Object argument) {
        // most pages need nothing
    }

    /** A white rounded panel that holds a table or a form. */
    protected static Ui.Card card(LayoutManager layout, int pad) {

        Ui.Card c = new Ui.Card(layout);
        c.setBorder(new EmptyBorder(pad, pad + 4, pad, pad + 4));

        return c;
    }
}
