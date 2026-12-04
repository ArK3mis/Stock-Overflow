package src.ui.pages.settings;

import src.ui.pages.Page;

import src.model.User;
import src.security.Session;
import src.service.UserService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.util.Arrays;
import javax.swing.*;

/** Settings > Account: your name, your password, sign out. */
public class AccountPage extends Page {

    private final JTextField txtName = new Ui.PlaceholderField("Full name", 22);
    private final JPasswordField txtCurrent = password();
    private final JPasswordField txtNew = password();
    private final JPasswordField txtConfirm = password();

    private final JLabel lblUsername = Ui.label(" ", Font.BOLD, 14, Theme.text());
    private final JLabel lblRole = Ui.label(" ", Font.PLAIN, 13, Theme.muted());
    private final JLabel lblLast = Ui.label(" ", Font.PLAIN, 12, Theme.muted());

    public AccountPage(Nav nav) {

        super(nav, "Account", "Your profile and password.");

        JButton signOut = Ui.button("Sign out", Ui.ButtonKind.SECONDARY);
        signOut.addActionListener(e -> nav.logout());
        addAction(signOut);

        // ---- Profile ----
        JButton saveName = Ui.button("Save name", Ui.ButtonKind.PRIMARY);
        saveName.addActionListener(e -> {
            if (Dialogs.guard(this, () -> new UserService().updateOwnName(txtName.getText()))) {
                setStatus("Your name was updated.");
                nav.rebuild();
            }
        });

        Ui.Card profile = card(new BorderLayout(0, 14), 16);
        profile.add(Ui.label("Profile", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);

        JPanel info = Ui.column();
        info.add(Ui.caption("USERNAME", Theme.muted()));
        info.add(Box.createVerticalStrut(4));
        info.add(lblUsername);
        info.add(Box.createVerticalStrut(2));
        info.add(lblRole);
        info.add(Box.createVerticalStrut(2));
        info.add(lblLast);
        info.add(Box.createVerticalStrut(14));
        info.add(Ui.field("FULL NAME", txtName));
        profile.add(info, BorderLayout.CENTER);
        profile.add(Ui.row(0, saveName), BorderLayout.SOUTH);

        // ---- Password ----
        JButton change = Ui.button("Change password", Ui.ButtonKind.PRIMARY);
        change.addActionListener(e -> changePassword());

        Ui.Card pw = card(new BorderLayout(0, 14), 16);
        pw.add(Ui.label("Password", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);

        JPanel fields = Ui.column();
        fields.add(Ui.field("CURRENT PASSWORD", txtCurrent));
        fields.add(Box.createVerticalStrut(10));
        fields.add(Ui.field("NEW PASSWORD", txtNew));
        fields.add(Box.createVerticalStrut(10));
        fields.add(Ui.field("CONFIRM NEW PASSWORD", txtConfirm));
        fields.add(Box.createVerticalStrut(8));
        fields.add(Ui.label("At least 8 characters, with a letter and a number.", Font.PLAIN, 11, Theme.muted()));
        pw.add(fields, BorderLayout.CENTER);
        pw.add(Ui.row(0, change), BorderLayout.SOUTH);

        JPanel body = Ui.panel(new GridLayout(1, 2, 16, 0));
        body.add(profile);
        body.add(pw);

        JPanel top = Ui.panel(new BorderLayout());
        top.add(body, BorderLayout.NORTH);
        top.setMaximumSize(new Dimension(900, 500));

        JPanel wrap = Ui.panel(new BorderLayout());
        wrap.add(top, BorderLayout.NORTH);

        setBody(scrollable(wrap));
    }

    private static JPasswordField password() {
        JPasswordField f = new JPasswordField(22);
        Ui.styleField(f);
        return f;
    }

    private void changePassword() {

        char[] current = txtCurrent.getPassword();
        char[] next = txtNew.getPassword();
        char[] confirm = txtConfirm.getPassword();

        try {
            if (current.length == 0 || next.length == 0) {
                Dialogs.warn(this, "Please fill in your current and new password.");
                return;
            }

            if (!Arrays.equals(next, confirm)) {
                Dialogs.warn(this, "The two new passwords do not match.");
                return;
            }

            // the service wipes the arrays it receives
            boolean ok = Dialogs.guard(this, () -> new UserService().changeOwnPassword(current, next));

            if (ok) {
                txtCurrent.setText("");
                txtNew.setText("");
                txtConfirm.setText("");
                setStatus("Your password was changed.");
                Dialogs.info(this, "Password changed", "Your password was changed. Use it the next time you sign in.");
            }

        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(next, '\0');
            Arrays.fill(confirm, '\0');
        }
    }

    @Override
    public void onShow() {

        User me = Session.user();

        if (me == null) {
            return;
        }

        lblUsername.setText(me.getUsername());
        lblRole.setText(me.getRole().label);
        lblLast.setText(me.getLastLogin() == null ? " " : "Last sign-in: " + Dates.format(me.getLastLogin()));
        txtName.setText(me.getFullName() == null ? "" : me.getFullName());
        setStatus(" ");
    }
}
