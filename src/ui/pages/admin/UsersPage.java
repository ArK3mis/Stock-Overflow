package src.ui.pages.admin;

import src.ui.pages.Page;

import src.model.User;
import src.security.Session;
import src.service.UserService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Administrators create accounts and choose what each role may do. */
public class UsersPage extends Page {

    private final UserService service = new UserService();
    private final List<User> users = new ArrayList<>();

    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"ID", "Username", "Full name", "Role", "Status", "Last sign-in", "Created"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT});

    private final JButton btnEdit = Ui.button("Edit", Ui.ButtonKind.SECONDARY);
    private final JButton btnReset = Ui.button("Reset password", Ui.ButtonKind.SECONDARY);

    public UsersPage(Nav nav) {

        super(nav, "User Management", "Create accounts and control what each person can do.");

        table.hideColumn(0);
        table.setEmptyMessage("No accounts found.");
        table.setWidths(140, 200, 120, 100, 140, 140);

        JButton add = Ui.button("+  Add user", Ui.ButtonKind.PRIMARY);
        addAction(add);

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.toolbar(null, Ui.row(8, btnEdit, btnReset)), BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);
        card.add(rolesHelp(), BorderLayout.SOUTH);
        setBody(card);

        add.addActionListener(e -> {
            if (UserDialog.create(this)) {
                onShow();
                setStatus("Account created.");
            }
        });

        btnEdit.addActionListener(e -> withSelected(u -> {
            if (UserDialog.edit(this, u, Session.user() != null && Session.user().getId() == u.getId())) {
                onShow();
                setStatus("Account updated.");
            }
        }));

        btnReset.addActionListener(e -> withSelected(u -> {
            if (UserDialog.resetPassword(this, u)) {
                setStatus("Password changed for " + u.getUsername() + ".");
            }
        }));

        table.getSelectionModel().addListSelectionListener(e -> {
            boolean has = table.getSelectedRow() >= 0;
            btnEdit.setEnabled(has);
            btnReset.setEnabled(has);
        });
        btnEdit.setEnabled(false);
        btnReset.setEnabled(false);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    btnEdit.doClick();
                }
            }
        });
    }

    private JComponent rolesHelp() {

        JPanel help = Ui.column();

        help.add(Ui.caption("WHAT EACH ROLE CAN DO", Theme.muted()));
        help.add(Box.createVerticalStrut(5));

        for (String line : new String[]{
                "Administrator: everything, including users, activity logs and backups.",
                "Manager: sales, returns, products, stock, reports and exports.",
                "Cashier: new sales, sales history, receipts and viewing products."}) {

            help.add(Ui.label(line, Font.PLAIN, 12, Theme.muted()));
        }

        return help;
    }

    private void withSelected(java.util.function.Consumer<User> action) {

        Object id = table.selectedValue(0);

        if (id == null) {
            return;
        }

        for (User u : users) {
            if (u.getId() == (Integer) id) {
                action.accept(u);
                return;
            }
        }
    }

    @Override
    public void onShow() {

        users.clear();

        List<User> loaded = new ArrayList<>();
        Dialogs.guard(this, () -> loaded.addAll(service.listUsers()));
        users.addAll(loaded);

        List<Object[]> rows = new ArrayList<>();

        for (User u : users) {
            rows.add(new Object[]{
                    u.getId(), u.getUsername(), u.getFullName() == null ? "" : u.getFullName(),
                    u.getRole().label,
                    new Ui.Status(u.isActive() ? "Active" : "Disabled", u.isActive() ? Ui.Level.OK : Ui.Level.NEUTRAL),
                    u.getLastLogin() == null ? "Never" : Dates.format(u.getLastLogin()),
                    Dates.format(u.getCreatedAt())});
        }

        table.setRows(rows);
        setStatus(users.size() + (users.size() == 1 ? " account" : " accounts")
                + ". Passwords are stored as secure hashes and can never be viewed.");
    }
}
