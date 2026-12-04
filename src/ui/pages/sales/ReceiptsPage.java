package src.ui.pages.sales;

import src.ui.pages.Page;

import src.dao.SaleDAO;
import src.model.Sale;
import src.model.SaleReturn;
import src.service.ReceiptService;
import src.service.SettingsService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;
import src.util.Money;

import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Find a sale, preview its receipt, print it or save it as a PDF. */
public class ReceiptsPage extends Page {

    private final SaleDAO dao = new SaleDAO();
    private final ReceiptService receipts = new ReceiptService();
    private final SettingsService settings = new SettingsService();

    private final JTextField txtSearch = new Ui.PlaceholderField("Search by receipt number…", 14);
    private final Ui.DataTable list = new Ui.DataTable(
            new String[]{"ID", "Receipt", "Date", "Total"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.RIGHT});

    private final JTextArea preview = new JTextArea();
    private final JButton btnPrint = Ui.button("Print", Ui.ButtonKind.PRIMARY);
    private final JButton btnPdf = Ui.button("Save as PDF", Ui.ButtonKind.SECONDARY);

    private List<String> currentLines = new ArrayList<>();
    private Sale currentSale;

    public ReceiptsPage(Nav nav) {

        super(nav, "Receipts", "Preview, print or save the receipt of any sale.");

        list.hideColumn(0);
        list.setEmptyMessage("No sales found.");
        list.setWidths(150, 120, 100);

        // ---- left: list ----
        Ui.Card left = card(new BorderLayout(0, 10), 14);
        left.add(txtSearch, BorderLayout.NORTH);
        left.add(Ui.tableScroll(list), BorderLayout.CENTER);

        // ---- right: preview ----
        preview.setEditable(false);
        preview.setFont(new Font(Font.MONOSPACED, Font.PLAIN, Math.round(13 * Theme.textSize().scale)));
        preview.setBackground(Theme.bg());
        preview.setForeground(Theme.text());
        preview.setBorder(new EmptyBorder(16, 20, 16, 20));
        preview.setText("Select a sale on the left to see its receipt.");

        JScrollPane previewScroll = new JScrollPane(preview);
        Ui.styleScroll(previewScroll);
        previewScroll.getViewport().setBackground(Theme.bg());
        previewScroll.setBorder(BorderFactory.createLineBorder(Theme.border(), 1));

        Ui.Card right = card(new BorderLayout(0, 10), 14);
        right.add(previewScroll, BorderLayout.CENTER);
        right.add(Ui.row(8, btnPrint, btnPdf), BorderLayout.SOUTH);

        JPanel body = Ui.panel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 0.38;
        c.insets = new Insets(0, 0, 0, 7);
        body.add(left, c);
        c.gridx = 1;
        c.weightx = 0.62;
        c.insets = new Insets(0, 7, 0, 0);
        body.add(right, c);

        setBody(body);

        btnPrint.setEnabled(false);
        btnPdf.setEnabled(false);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { loadList(); }
            public void removeUpdate(DocumentEvent e) { loadList(); }
            public void changedUpdate(DocumentEvent e) { loadList(); }
        });

        list.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && list.getSelectedRow() >= 0) {
                show((Integer) list.selectedValue(0));
            }
        });

        btnPrint.addActionListener(e -> Dialogs.guard(this, () -> {
            if (receipts.print(currentLines, "Receipt " + currentSale.getReceiptNo())) {
                setStatus("Receipt sent to the printer.");
            }
        }));

        btnPdf.addActionListener(e -> {
            File file = Dialogs.chooseSave(this, "Save receipt", currentSale.getReceiptNo() + ".pdf", "pdf");
            if (file != null && Dialogs.guard(this, () -> receipts.savePdf(currentLines, file))) {
                setStatus("Saved " + file.getName());
            }
        });
    }

    @Override
    public void onShow() {
        loadList();
    }

    /** A sale id (or Sale) sent from another page. */
    @Override
    public void open(Object argument) {

        txtSearch.setText("");
        loadList();

        if (argument instanceof Integer) {
            int id = (Integer) argument;
            for (int r = 0; r < list.getRowCount(); r++) {
                if ((Integer) list.valueAt(r, 0) == id) {
                    list.setRowSelectionInterval(r, r);
                    list.scrollRectToVisible(list.getCellRect(r, 0, true));
                    return;
                }
            }
            show(id);
        }
    }

    private void loadList() {

        SaleDAO.Filter f = new SaleDAO.Filter();
        f.text = txtSearch.getText();
        f.limit = 300;

        List<Sale> sales = Dialogs.query(this, () -> dao.search(f), new ArrayList<Sale>());

        List<Object[]> rows = new ArrayList<>();
        for (Sale s : sales) {
            rows.add(new Object[]{s.getId(), s.getReceiptNo(), s.getSaleDate(), s.getTotal()});
        }

        list.setRows(rows);
        setStatus(sales.size() + (sales.size() == 1 ? " receipt" : " receipts"));
    }

    private void show(int saleId) {

        Sale sale = Dialogs.query(this, () -> dao.findById(saleId), null);

        if (sale == null) {
            return;
        }

        List<SaleReturn> returns = Dialogs.query(this, () -> dao.returnsForSale(saleId),
                new ArrayList<SaleReturn>());

        currentSale = sale;
        currentLines = receipts.lines(sale, settings.loadStoreInfo(), returns);

        preview.setText(String.join("\n", currentLines));
        preview.setCaretPosition(0);

        btnPrint.setEnabled(true);
        btnPdf.setEnabled(true);
    }
}
