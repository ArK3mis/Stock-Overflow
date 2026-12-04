package src.ui.pages.inventory;

import src.service.InventoryService;
import src.service.InventoryService.Mode;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Add stock, remove stock or set a counted quantity. Every change is written to the inventory log. */
final class StockAdjustDialog {

    private StockAdjustDialog() {
    }

    /** @return true when the stock was changed */
    static boolean show(Component parent, int productId, String productName, int currentQty, Mode initialMode) {

        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Adjust stock", Dialog.ModalityType.APPLICATION_MODAL);

        JComboBox<Mode> cmbMode = Ui.combo(Mode.values());
        cmbMode.setSelectedItem(initialMode);

        JTextField txtQty = new Ui.PlaceholderField("Quantity", 8);
        JTextField txtNote = new Ui.PlaceholderField("Reason", 24);
        JLabel lblHint = Ui.label(" ", Font.PLAIN, 12, Theme.muted());
        lblHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        Runnable updateHint = () -> {
            Mode m = (Mode) cmbMode.getSelectedItem();
            lblHint.setText(m == Mode.STOCK_IN ? "Enter how many units arrived. Reason is optional."
                    : m == Mode.STOCK_OUT ? "Enter how many units to remove (damaged, lost...). Reason is required."
                    : "Enter the quantity you counted. Reason is required.");
        };
        updateHint.run();
        cmbMode.addActionListener(e -> updateHint.run());

        JPanel form = Ui.column();
        form.add(Ui.label(productName, Font.BOLD, 15, Theme.text()));
        form.add(Box.createVerticalStrut(2));
        form.add(Ui.label("Currently in stock: " + currentQty, Font.PLAIN, 12, Theme.muted()));
        form.add(Box.createVerticalStrut(14));
        form.add(Ui.field("ACTION", cmbMode));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("QUANTITY", txtQty));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("REASON", txtNote));
        form.add(Box.createVerticalStrut(8));
        form.add(lblHint);

        boolean[] changed = {false};

        JButton save = Ui.button("Save", Ui.ButtonKind.PRIMARY);
        JButton cancel = Ui.button("Cancel", Ui.ButtonKind.SECONDARY);
        cancel.addActionListener(e -> dialog.dispose());

        save.addActionListener(e -> {

            Integer qty = src.util.Validation.parseInt(txtQty.getText(), 0, 1_000_000);

            if (qty == null) {
                Dialogs.warn(dialog, "Enter a whole number for the quantity.");
                return;
            }

            Mode mode = (Mode) cmbMode.getSelectedItem();

            if (Dialogs.guard(dialog, () -> new InventoryService().adjust(productId, mode, qty, txtNote.getText()))) {
                changed[0] = true;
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
        root.setPreferredSize(new Dimension(400, root.getPreferredSize().height));

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return changed[0];
    }
}
