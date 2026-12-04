package src.ui.pages.admin;

import src.ui.pages.Page;

import src.db.SchemaManager;
import src.service.BackupService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.io.File;
import java.time.LocalDateTime;
import javax.swing.*;

/** Save a copy of the whole database to a file, or bring an earlier copy back. */
public class BackupPage extends Page {

    private final BackupService service = new BackupService();

    private final JLabel lblResult = Ui.label(" ", Font.PLAIN, 13, Theme.muted());

    public BackupPage(Nav nav) {

        super(nav, "Backup & Restore", "Protect your data with a backup file you can keep somewhere safe.");

        JButton backup = Ui.button("Create backup…", Ui.ButtonKind.PRIMARY);
        JButton restore = Ui.button("Restore from backup…", Ui.ButtonKind.SECONDARY);

        backup.addActionListener(e -> createBackup());
        restore.addActionListener(e -> restoreBackup());

        Ui.Card backupCard = card(new BorderLayout(0, 12), 16);
        backupCard.add(Ui.label("Create a backup", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);
        backupCard.add(note(
                "Saves every product, sale, return, user and log into one file.",
                "Do this regularly, and always before restoring or making big changes.",
                "Keep the file somewhere other than this computer too (USB drive or cloud folder)."),
                BorderLayout.CENTER);
        backupCard.add(Ui.row(0, backup), BorderLayout.SOUTH);

        Ui.Card restoreCard = card(new BorderLayout(0, 12), 16);
        restoreCard.add(Ui.label("Restore a backup", Font.BOLD, 16, Theme.text()), BorderLayout.NORTH);
        restoreCard.add(note(
                "Replaces ALL current data with the data in the backup file.",
                "Anything entered after the backup was made will be gone.",
                "A safety copy of the current data is saved automatically first, so a restore can be undone."),
                BorderLayout.CENTER);
        restoreCard.add(Ui.row(0, restore), BorderLayout.SOUTH);

        JPanel body = Ui.column();
        body.add(wide(backupCard));
        body.add(Box.createVerticalStrut(16));
        body.add(wide(restoreCard));
        body.add(Box.createVerticalStrut(14));
        body.add(lblResult);

        setBody(scrollable(body));
    }

    private JComponent wide(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(880, c.getPreferredSize().height));
        return c;
    }

    private JComponent note(String... lines) {

        JPanel p = Ui.column();

        for (String line : lines) {
            p.add(Ui.label(line, Font.PLAIN, 13, Theme.muted()));
            p.add(Box.createVerticalStrut(4));
        }

        return p;
    }

    @Override
    public void onShow() {
        setStatus(" ");
    }

    private void createBackup() {

        String name = "stock-overflow-backup-" + LocalDateTime.now().format(Dates.FILE_STAMP);

        File file = Dialogs.chooseSave(this, "Save backup", name + ".sql", "sql");

        if (file == null) {
            return;
        }

        setBusy("Creating backup…");

        BackupService.Summary[] summary = new BackupService.Summary[1];

        boolean ok = Dialogs.guard(this, () -> summary[0] = service.backup(file));

        if (ok) {
            lblResult.setText("Backup saved: " + file.getName() + "  ("
                    + summary[0].tables + " tables, " + summary[0].rows + " records)");
            Dialogs.info(this, "Backup complete", "Your backup was saved to:\n" + file.getAbsolutePath());
        } else {
            lblResult.setText("The backup was not created.");
        }

        setCursor(Cursor.getDefaultCursor());
    }

    private void restoreBackup() {

        File file = Dialogs.chooseOpen(this, "Choose a backup file", "sql");

        if (file == null) {
            return;
        }

        boolean sure = Dialogs.confirm(this, "Restore this backup?",
                "This will REPLACE all current data with the contents of:\n\n" + file.getName()
                        + "\n\nA safety copy of the current data is saved first. Continue?",
                "Restore");

        if (!sure) {
            return;
        }

        setBusy("Restoring… please wait");

        BackupService.Summary[] summary = new BackupService.Summary[1];

        File folder = file.getAbsoluteFile().getParentFile();

        boolean ok = Dialogs.guard(this, () -> summary[0] = service.restore(file, folder));

        setCursor(Cursor.getDefaultCursor());

        if (ok) {

            try {
                SchemaManager.recheck();
            } catch (RuntimeException e) {
                System.err.println("Schema check after restore failed: " + e.getMessage());
            }

            lblResult.setText("Restored " + summary[0].tables + " tables.");

            Dialogs.info(this, "Restore complete",
                    "The backup was restored.\n\nA safety copy of the previous data was saved to:\n"
                            + summary[0].safetyCopy.getAbsolutePath());

            nav.rebuild();

        } else {
            lblResult.setText("The restore was not completed.");
        }
    }

    private void setBusy(String message) {
        lblResult.setText(message);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        paintImmediately(0, 0, getWidth(), getHeight());
    }
}
