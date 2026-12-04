package src.ui.pages.inventory;

import src.dao.LookupDAO;
import src.dao.LookupDAO.Kind;
import src.service.LookupService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Add or rename a category, brand or supplier. */
final class LookupEditDialog {

    private LookupEditDialog() {
    }

    /** @param existing null to add a new entry. @return the new id (add), the id (edit) or -1 if cancelled */
    static int show(Component parent, Kind kind, LookupDAO.Row existing) {

        Window owner = SwingUtilities.getWindowAncestor(parent);
        boolean adding = existing == null;
        JDialog dialog = new JDialog(owner, (adding ? "Add " : "Edit ") + kind.label.toLowerCase(),
                Dialog.ModalityType.APPLICATION_MODAL);

        JTextField txtName = new Ui.PlaceholderField(kind.label + " name", 22);
        JTextField txtPhone = new Ui.PlaceholderField("Phone (optional)", 22);
        JTextField txtEmail = new Ui.PlaceholderField("Email (optional)", 22);

        if (!adding) {
            txtName.setText(existing.name);
            txtPhone.setText(existing.phone == null ? "" : existing.phone);
            txtEmail.setText(existing.email == null ? "" : existing.email);
        }

        JPanel form = Ui.column();
        form.add(Ui.field("NAME", txtName));

        if (kind == Kind.SUPPLIER) {
            form.add(Box.createVerticalStrut(10));
            form.add(Ui.field("PHONE", txtPhone));
            form.add(Box.createVerticalStrut(10));
            form.add(Ui.field("EMAIL", txtEmail));
        }

        int[] result = {-1};
        LookupService service = new LookupService(kind);

        JButton save = Ui.button(adding ? "Add" : "Save", Ui.ButtonKind.PRIMARY);
        JButton cancel = Ui.button("Cancel", Ui.ButtonKind.SECONDARY);
        cancel.addActionListener(e -> dialog.dispose());

        save.addActionListener(e -> {

            boolean ok = Dialogs.guard(dialog, () -> {
                if (adding) {
                    result[0] = service.add(txtName.getText(), txtPhone.getText(), txtEmail.getText());
                } else {
                    service.update(existing.id, txtName.getText(), txtPhone.getText(), txtEmail.getText());
                    result[0] = existing.id;
                }
            });

            if (ok) {
                dialog.dispose();
            }
        });

        JPanel buttons = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancel);
        buttons.add(save);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Theme.card());
        root.setBorder(new EmptyBorder(20, 22, 18, 22));
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        root.setPreferredSize(new Dimension(380, root.getPreferredSize().height));

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return result[0];
    }
}
