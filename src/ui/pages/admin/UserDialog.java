package src.ui.pages.admin;

import src.model.User;
import src.security.Role;
import src.service.UserService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;

import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Create an account, edit one, or set a new password for one. */
final class UserDialog {

    private UserDialog() {
    }

    private static JPasswordField passwordField() {
        JPasswordField f = new JPasswordField(22);
        Ui.styleField(f);
        f.setPreferredSize(new Dimension(200, 38));
        return f;
    }

    private static JDialog dialog(Component parent, String title) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        return new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
    }

    private static boolean run(JDialog dialog, Component parent, JPanel form, JButton save) {

        JButton cancel = Ui.button("Cancel", Ui.ButtonKind.SECONDARY);
        cancel.addActionListener(e -> dialog.dispose());

        JPanel buttons = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancel);
        buttons.add(save);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Theme.card());
        root.setBorder(new EmptyBorder(20, 22, 18, 22));
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        root.setPreferredSize(new Dimension(400, root.getPreferredSize().height));

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return Boolean.TRUE.equals(dialog.getRootPane().getClientProperty("saved"));
    }

    // -----------------------------------------------------

    static boolean create(Component parent) {

        JDialog dialog = dialog(parent, "Add user");

        JTextField txtUser = new Ui.PlaceholderField("Username (letters, numbers, . _ -)", 22);
        JTextField txtName = new Ui.PlaceholderField("Full name", 22);
        JComboBox<Role> cmbRole = Ui.combo(Role.values());
        cmbRole.setSelectedItem(Role.CASHIER);
        JPasswordField txtPass = passwordField();
        JPasswordField txtConfirm = passwordField();

        JPanel form = Ui.column();
        form.add(Ui.field("USERNAME", txtUser));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("FULL NAME", txtName));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("ROLE", cmbRole));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("PASSWORD", txtPass));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("CONFIRM PASSWORD", txtConfirm));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.label("At least 8 characters, with a letter and a number.", Font.PLAIN, 11, Theme.muted()));

        JButton save = Ui.button("Create account", Ui.ButtonKind.PRIMARY);

        save.addActionListener(e -> {

            char[] pass = txtPass.getPassword();
            char[] confirm = txtConfirm.getPassword();

            try {
                if (!Arrays.equals(pass, confirm)) {
                    Dialogs.warn(dialog, "The two passwords do not match.");
                    return;
                }

                // the service wipes `pass` after use
                boolean ok = Dialogs.guard(dialog, () ->
                        new UserService().createUser(txtUser.getText(), txtName.getText(),
                                (Role) cmbRole.getSelectedItem(), pass));

                if (ok) {
                    dialog.getRootPane().putClientProperty("saved", Boolean.TRUE);
                    dialog.dispose();
                }

            } finally {
                Arrays.fill(pass, '\0');
                Arrays.fill(confirm, '\0');
            }
        });

        return run(dialog, parent, form, save);
    }

    // -----------------------------------------------------

    static boolean edit(Component parent, User user, boolean isSelf) {

        JDialog dialog = dialog(parent, "Edit user");

        JTextField txtName = new Ui.PlaceholderField("Full name", 22);
        txtName.setText(user.getFullName() == null ? "" : user.getFullName());
        JComboBox<Role> cmbRole = Ui.combo(Role.values());
        cmbRole.setSelectedItem(user.getRole());
        JCheckBox chkActive = Ui.checkBox("Account is active (can sign in)");
        chkActive.setForeground(Theme.text());
        chkActive.setSelected(user.isActive());

        if (isSelf) {
            cmbRole.setEnabled(false);
            chkActive.setEnabled(false);
        }

        JPanel form = Ui.column();
        form.add(Ui.field("USERNAME", readOnly(user.getUsername())));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("FULL NAME", txtName));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("ROLE", cmbRole));
        form.add(Box.createVerticalStrut(12));
        form.add(chkActive);

        if (isSelf) {
            form.add(Box.createVerticalStrut(8));
            form.add(Ui.label("You cannot change your own role or disable your own account.",
                    Font.PLAIN, 11, Theme.muted()));
        }

        JButton save = Ui.button("Save changes", Ui.ButtonKind.PRIMARY);

        save.addActionListener(e -> {

            boolean ok = Dialogs.guard(dialog, () ->
                    new UserService().updateUser(user.getId(), txtName.getText(),
                            (Role) cmbRole.getSelectedItem(), chkActive.isSelected()));

            if (ok) {
                dialog.getRootPane().putClientProperty("saved", Boolean.TRUE);
                dialog.dispose();
            }
        });

        return run(dialog, parent, form, save);
    }

    private static JTextField readOnly(String text) {
        JTextField f = new JTextField(text);
        Ui.styleField(f);
        f.setEditable(false);
        f.setBackground(Theme.control());
        f.setForeground(Theme.muted());
        return f;
    }

    // -----------------------------------------------------

    static boolean resetPassword(Component parent, User user) {

        JDialog dialog = dialog(parent, "Reset password");

        JPasswordField txtPass = passwordField();
        JPasswordField txtConfirm = passwordField();

        JPanel form = Ui.column();
        form.add(Ui.label("New password for \"" + user.getUsername() + "\"", Font.BOLD, 13, Theme.text()));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("NEW PASSWORD", txtPass));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("CONFIRM PASSWORD", txtConfirm));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.label("At least 8 characters, with a letter and a number.", Font.PLAIN, 11, Theme.muted()));

        JButton save = Ui.button("Set password", Ui.ButtonKind.PRIMARY);

        save.addActionListener(e -> {

            char[] pass = txtPass.getPassword();
            char[] confirm = txtConfirm.getPassword();

            try {
                if (!Arrays.equals(pass, confirm)) {
                    Dialogs.warn(dialog, "The two passwords do not match.");
                    return;
                }

                boolean ok = Dialogs.guard(dialog, () -> new UserService().resetPassword(user.getId(), pass));

                if (ok) {
                    dialog.getRootPane().putClientProperty("saved", Boolean.TRUE);
                    dialog.dispose();
                }

            } finally {
                Arrays.fill(pass, '\0');
                Arrays.fill(confirm, '\0');
            }
        });

        return run(dialog, parent, form, save);
    }
}
