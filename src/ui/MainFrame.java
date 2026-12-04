package src.ui;

import src.model.User;
import src.security.Session;
import src.service.ActivityLogger;
import src.ui.pages.Page;
import src.util.AppPrefs;

import java.awt.*;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * The main window: a sidebar with the five sections, and the screen that is open.
 * Screens are created the first time they are opened and kept until the theme changes.
 */
public class MainFrame extends JFrame implements Page.Nav {

    private final CardLayout cards = new CardLayout();
    private JPanel host;

    private final Map<String, Page> pages = new HashMap<>();
    private final Map<String, Ui.NavItem> items = new LinkedHashMap<>();
    private final Map<String, Ui.NavItem> headers = new HashMap<>();
    private final Map<String, JPanel> groupBodies = new HashMap<>();

    private String currentId;

    public MainFrame() {

        Theme.install();

        setTitle("Stock Overflow");

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();

        setSize(Math.min(1320, screen.width), Math.min(820, screen.height));
        setMinimumSize(new Dimension(Math.min(1180, screen.width), Math.min(660, screen.height)));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setContentPane(createRoot());

        PageRegistry.Entry start = PageRegistry.find(AppPrefs.startPage());

        if (start == null || !start.allowed()) {
            start = PageRegistry.firstAllowed();
        }

        if (start != null) {
            showPage(start.id, null);
        }

        setVisible(true);
    }

    // =====================================================
    // NAVIGATION (Page.Nav)
    // =====================================================

    @Override
    public void go(String pageId, Object argument) {

        PageRegistry.Entry entry = PageRegistry.find(pageId);

        if (entry == null || !entry.allowed()) {
            Dialogs.warn(this, "You do not have permission to open that screen.");
            return;
        }

        showPage(pageId, argument);
    }

    @Override
    public void rebuild() {

        String id = currentId;

        pages.clear();

        setContentPane(createRoot());

        if (id != null) {
            showPage(id, null);
        }

        revalidate();
        repaint();
    }

    @Override
    public void logout() {

        if (AppPrefs.confirmLogout()
                && !Dialogs.confirm(this, "Sign out?", "Do you want to sign out of Stock Overflow?", "Sign out")) {
            return;
        }

        ActivityLogger.log("LOGOUT", "Signed out");
        Session.end();

        dispose();

        SwingUtilities.invokeLater(LoginFrame::new);
    }

    private void showPage(String id, Object argument) {

        PageRegistry.Entry entry = PageRegistry.find(id);

        if (entry == null) {
            return;
        }

        Page page = pages.get(id);

        if (page == null) {

            page = entry.create(this);
            pages.put(id, page);
            host.add(page, id);
        }

        currentId = id;

        cards.show(host, id);

        for (Map.Entry<String, Ui.NavItem> e : items.entrySet()) {
            e.getValue().setActive(e.getKey().equals(id));
        }

        // Keep the menu short: only the section that contains this screen stays open
        for (Map.Entry<String, Ui.NavItem> h : headers.entrySet()) {
            setExpanded(h.getKey(), h.getKey().equals(entry.group));
            h.getValue().setSectionActive(h.getKey().equals(entry.group));
        }

        try {
            page.onShow();

            if (argument != null) {
                page.open(argument);
            }

        } catch (SecurityException e) {
            Dialogs.warn(this, "You do not have permission to view this screen.");
        } catch (RuntimeException e) {
            System.err.println("Could not open \"" + id + "\": " + e);
            e.printStackTrace();
            Dialogs.error(this, "This screen could not be loaded. Please try again.");
        }

        setTitle("Stock Overflow  |  " + entry.label);
    }

    // =====================================================
    // LAYOUT
    // =====================================================

    private JPanel createRoot() {

        items.clear();
        headers.clear();
        groupBodies.clear();

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.bg());

        host = new JPanel(cards);
        host.setBackground(Theme.bg());

        root.add(createSidebar(), BorderLayout.WEST);
        root.add(host, BorderLayout.CENTER);

        return root;
    }

    private JComponent createSidebar() {

        JPanel menu = new Ui.ScrollPanel(null);
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setOpaque(false);
        menu.setBorder(new EmptyBorder(26, 16, 10, 16));

        menu.add(Ui.label("STOCK", Font.BOLD, 24, Theme.onSecondary()));
        menu.add(Ui.label("OVERFLOW", Font.BOLD, 24, Theme.onSecondary()));
        menu.add(Box.createVerticalStrut(5));
        menu.add(Ui.label("INVENTORY MANAGEMENT", Font.BOLD, 10, Theme.onSecondaryMuted()));
        menu.add(Box.createVerticalStrut(24));

        for (String group : PageRegistry.GROUPS) {

            java.util.List<PageRegistry.Entry> entries = PageRegistry.visibleIn(group);

            if (entries.isEmpty()) {
                continue;
            }

            // The Dashboard is a single screen: show it directly, without a heading
            if (PageRegistry.DASHBOARD.equals(group)) {

                PageRegistry.Entry e = entries.get(0);
                Ui.NavItem item = new Ui.NavItem(e.label, Ui.NavIcon.DASHBOARD);
                item.setOnClick(() -> showPage(e.id, null));
                items.put(e.id, item);
                menu.add(item);
                menu.add(Box.createVerticalStrut(6));
                continue;
            }

            Ui.NavItem header = new Ui.NavItem(group, iconFor(group));
            header.setExpanded(false);
            headers.put(group, header);

            JPanel body = Ui.column();
            body.setBorder(new EmptyBorder(0, 6, 6, 0));

            for (PageRegistry.Entry e : entries) {

                Ui.NavItem item = new Ui.NavItem(e.label, Ui.NavIcon.NONE);
                item.setOnClick(() -> showPage(e.id, null));
                items.put(e.id, item);
                body.add(item);
                body.add(Box.createVerticalStrut(2));
            }

            body.setVisible(false);
            groupBodies.put(group, body);

            header.setOnClick(() -> setExpanded(group, !body.isVisible()));

            menu.add(header);
            menu.add(body);
            menu.add(Box.createVerticalStrut(4));
        }

        JScrollPane scroll = new JScrollPane(menu,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        Ui.styleScroll(scroll, Theme.secondary());
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(8, 8));

        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.secondary());
        sidebar.setPreferredSize(new Dimension(Math.round(282 * Theme.textSize().scale), 0));
        sidebar.add(scroll, BorderLayout.CENTER);
        sidebar.add(createUserBar(), BorderLayout.SOUTH);

        return sidebar;
    }

    private void setExpanded(String group, boolean expanded) {

        JPanel body = groupBodies.get(group);
        Ui.NavItem header = headers.get(group);

        if (body == null || header == null) {
            return;
        }

        body.setVisible(expanded);
        header.setExpanded(expanded);
        body.getParent().revalidate();
        body.getParent().repaint();
    }

    private JComponent createUserBar() {

        User me = Session.user();

        JPanel bar = new JPanel(new BorderLayout(0, 10));
        bar.setBackground(Theme.secondary());
        bar.setBorder(new EmptyBorder(12, 16, 16, 16));

        JSeparator line = new JSeparator();
        line.setForeground(Theme.mix(Theme.secondary(), Theme.onSecondary(), 0.2f));

        JPanel who = Ui.column();
        who.add(Ui.label(me == null ? "" : me.getDisplayName(), Font.BOLD, 13, Theme.onSecondary()));
        who.add(Box.createVerticalStrut(2));
        who.add(Ui.label(me == null ? "" : me.getRole().label, Font.PLAIN, 11, Theme.onSecondaryMuted()));

        JButton out = Ui.button("Sign out", Ui.ButtonKind.SECONDARY);
        out.addActionListener(e -> logout());

        bar.add(line, BorderLayout.NORTH);
        bar.add(who, BorderLayout.CENTER);
        bar.add(out, BorderLayout.EAST);

        return bar;
    }

    /** The icon shown beside each section heading. */
    private static Icons.Kind iconFor(String group) {

        switch (group) {
            case PageRegistry.SALES:
                return Icons.Kind.SALES;
            case PageRegistry.INVENTORY:
                return Icons.Kind.INVENTORY;
            case PageRegistry.ADMIN:
                return Icons.Kind.REPORTS;
            case PageRegistry.SETTINGS:
                return Icons.Kind.SETTINGS;
            default:
                return Icons.Kind.NONE;
        }
    }
}
