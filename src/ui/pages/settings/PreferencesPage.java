package src.ui.pages.settings;

import src.ui.pages.Page;

import src.security.Permission;
import src.security.Session;
import src.service.SettingsService;
import src.service.SettingsService.StoreInfo;
import src.ui.Dialogs;
import src.ui.PageRegistry;
import src.ui.Theme;
import src.ui.Ui;
import src.util.AppPrefs;

import java.awt.*;
import java.util.List;
import javax.swing.*;

/** Settings > Preferences: start page, sign-out prompt, and the store details printed on receipts. */
public class PreferencesPage extends Page {

    private final SettingsService settings = new SettingsService();
    private final boolean canEditStore = Session.can(Permission.STORE_SETTINGS);

    private final JComboBox<PageRegistry.Entry> cmbStart;
    private final JCheckBox chkConfirm = Ui.checkBox("Ask me to confirm before signing out");

    private final JTextField txtStore = new Ui.PlaceholderField("Store name", 24);
    private final JTextField txtAddress = new Ui.PlaceholderField("Address (optional)", 24);
    private final JTextField txtFooter = new Ui.PlaceholderField("Message at the bottom of receipts", 24);

    public PreferencesPage(Nav nav) {

        super(nav, "Preferences", "How the app starts, and the details printed on receipts.");

        // ---- This computer ----
        List<PageRegistry.Entry> choices = PageRegistry.visible();
        cmbStart = Ui.combo(choices.toArray(new PageRegistry.Entry[0]));
        cmbStart.setPreferredSize(new Dimension(260, 38));

        for (PageRegistry.Entry e : choices) {
            if (e.id.equals(AppPrefs.startPage())) {
                cmbStart.setSelectedItem(e);
            }
        }

        chkConfirm.setForeground(Theme.text());
        chkConfirm.setSelected(AppPrefs.confirmLogout());

        JButton saveLocal = Ui.button("Save preferences", Ui.ButtonKind.PRIMARY);
        saveLocal.addActionListener(e -> {
            PageRegistry.Entry chosen = (PageRegistry.Entry) cmbStart.getSelectedItem();
            if (chosen != null) {
                AppPrefs.setStartPage(chosen.id);
            }
            AppPrefs.setConfirmLogout(chkConfirm.isSelected());
            setStatus("Preferences saved on this computer.");
        });

        Ui.Card local = card(new BorderLayout(0, 14), 16);
        local.add(Ui.label("On this computer", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);

        JPanel localBody = Ui.column();
        localBody.add(Ui.field("OPEN THIS SCREEN AFTER SIGNING IN", cmbStart));
        localBody.add(Box.createVerticalStrut(14));
        localBody.add(chkConfirm);
        local.add(localBody, BorderLayout.CENTER);
        local.add(Ui.row(0, saveLocal), BorderLayout.SOUTH);

        // ---- Store details ----
        Ui.Card store = card(new BorderLayout(0, 14), 16);
        store.add(Ui.label("Store details", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);

        JPanel storeBody = Ui.column();
        storeBody.add(Ui.field("STORE NAME", txtStore));
        storeBody.add(Box.createVerticalStrut(10));
        storeBody.add(Ui.field("ADDRESS", txtAddress));
        storeBody.add(Box.createVerticalStrut(10));
        storeBody.add(Ui.field("RECEIPT MESSAGE", txtFooter));
        storeBody.add(Box.createVerticalStrut(8));
        storeBody.add(Ui.label(canEditStore
                        ? "Shown on every receipt. Shared by all computers using this database."
                        : "Only an administrator can change the store details.",
                Font.PLAIN, 11, Theme.muted()));
        store.add(storeBody, BorderLayout.CENTER);

        txtStore.setEditable(canEditStore);
        txtAddress.setEditable(canEditStore);
        txtFooter.setEditable(canEditStore);

        if (canEditStore) {
            JButton saveStore = Ui.button("Save store details", Ui.ButtonKind.PRIMARY);
            saveStore.addActionListener(e -> {
                StoreInfo info = new StoreInfo();
                info.name = txtStore.getText();
                info.address = txtAddress.getText();
                info.footer = txtFooter.getText();
                if (Dialogs.guard(this, () -> settings.saveStoreInfo(info))) {
                    setStatus("Store details saved.");
                }
            });
            store.add(Ui.row(0, saveStore), BorderLayout.SOUTH);
        }

        JButton reset = Ui.button("Reset preferences", Ui.ButtonKind.SECONDARY);
        reset.addActionListener(e -> {
            AppPrefs.reset();
            nav.rebuild();
        });

        JPanel grid = Ui.panel(new GridLayout(1, 2, 16, 0));
        grid.add(local);
        grid.add(store);

        JPanel wrap = Ui.panel(new BorderLayout(0, 16));
        wrap.add(grid, BorderLayout.NORTH);
        wrap.add(Ui.row(0, reset), BorderLayout.CENTER);

        setBody(scrollable(wrap));
    }

    @Override
    public void onShow() {

        StoreInfo info = settings.loadStoreInfo();

        txtStore.setText(info.name);
        txtAddress.setText(info.address);
        txtFooter.setText(info.footer);

        setStatus(" ");
    }
}
