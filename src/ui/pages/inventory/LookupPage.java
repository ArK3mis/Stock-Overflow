package src.ui.pages.inventory;

import src.ui.pages.Page;

import src.dao.LookupDAO;
import src.dao.LookupDAO.Kind;
import src.security.Permission;
import src.security.Session;
import src.service.LookupService;
import src.ui.Dialogs;
import src.ui.Ui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** One screen for categories, brands and suppliers (they all work the same way). */
public class LookupPage extends Page {

    private final Kind kind;
    private final LookupService service;
    private final Ui.DataTable table;
    private final JTextField txtSearch;
    private final List<LookupDAO.Row> rows = new ArrayList<>();

    private final JButton btnEdit = Ui.button("Edit", Ui.ButtonKind.SECONDARY);
    private final JButton btnDelete = Ui.button("Delete", Ui.ButtonKind.SECONDARY);

    public LookupPage(Nav nav, Kind kind) {

        super(nav, plural(kind), subtitle(kind));

        this.kind = kind;
        this.service = new LookupService(kind);

        boolean supplier = kind == Kind.SUPPLIER;

        table = supplier
                ? new Ui.DataTable(new String[]{"ID", "Name", "Phone", "Email", "Products"},
                new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                        SwingConstants.CENTER})
                : new Ui.DataTable(new String[]{"ID", "Name", "Products"},
                new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.CENTER});

        table.hideColumn(0);
        table.setEmptyMessage("Nothing here yet. Use \"Add " + kind.label.toLowerCase() + "\".");

        txtSearch = new Ui.PlaceholderField("Search " + plural(kind).toLowerCase() + "…", 18);

        boolean manage = Session.can(Permission.LOOKUP_MANAGE);

        JButton add = Ui.button("+  Add " + kind.label.toLowerCase(), Ui.ButtonKind.PRIMARY);
        add.setVisible(manage);
        btnEdit.setVisible(manage);
        btnDelete.setVisible(manage);
        addAction(add);

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.toolbar(txtSearch, Ui.row(8, btnEdit, btnDelete)), BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);
        setBody(card);

        add.addActionListener(e -> {
            if (LookupEditDialog.show(this, kind, null) > 0) {
                onShow();
            }
        });

        btnEdit.addActionListener(e -> edit());
        btnDelete.addActionListener(e -> delete());

        table.getSelectionModel().addListSelectionListener(e -> {
            boolean has = table.getSelectedRow() >= 0;
            btnEdit.setEnabled(has);
            btnDelete.setEnabled(has);
        });
        btnEdit.setEnabled(false);
        btnDelete.setEnabled(false);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { table.filterText(txtSearch.getText()); }
            public void removeUpdate(DocumentEvent e) { table.filterText(txtSearch.getText()); }
            public void changedUpdate(DocumentEvent e) { table.filterText(txtSearch.getText()); }
        });
    }

    private static String plural(Kind kind) {
        return kind == Kind.CATEGORY ? "Categories" : kind.label + "s";
    }

    private static String subtitle(Kind kind) {
        switch (kind) {
            case CATEGORY: return "Group your products so they are easy to find.";
            case BRAND: return "The brands you stock.";
            default: return "The companies you buy stock from.";
        }
    }

    private LookupDAO.Row selected() {

        Object id = table.selectedValue(0);

        if (id == null) return null;

        for (LookupDAO.Row r : rows) {
            if (r.id == (Integer) id) return r;
        }

        return null;
    }

    private void edit() {

        LookupDAO.Row row = selected();

        if (row != null && LookupEditDialog.show(this, kind, row) > 0) {
            onShow();
        }
    }

    private void delete() {

        LookupDAO.Row row = selected();

        if (row == null) return;

        if (row.productCount > 0) {
            Dialogs.warn(this, "\"" + row.name + "\" is used by " + row.productCount
                    + " product(s). Move those products to another " + kind.label.toLowerCase() + " first.");
            return;
        }

        if (Dialogs.confirm(this, "Delete " + kind.label.toLowerCase() + "?",
                "Delete \"" + row.name + "\"? This cannot be undone.", "Delete")
                && Dialogs.guard(this, () -> service.delete(row.id, row.name))) {
            onShow();
            setStatus("Deleted \"" + row.name + "\".");
        }
    }

    @Override
    public void onShow() {

        rows.clear();
        rows.addAll(Dialogs.query(this, service::list, new ArrayList<LookupDAO.Row>()));

        List<Object[]> data = new ArrayList<>();

        for (LookupDAO.Row r : rows) {
            data.add(kind == Kind.SUPPLIER
                    ? new Object[]{r.id, r.name, r.phone == null ? "" : r.phone, r.email == null ? "" : r.email, r.productCount}
                    : new Object[]{r.id, r.name, r.productCount});
        }

        table.setRows(data);
        table.filterText(txtSearch.getText());
        setStatus(rows.size() + (rows.size() == 1 ? " entry" : " entries")
                + "  ·  \"Products\" counts the active products using each one.");
    }
}
