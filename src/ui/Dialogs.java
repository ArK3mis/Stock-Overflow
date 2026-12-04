package src.ui;

import src.service.BusinessException;

import java.awt.Component;
import java.io.File;
import java.sql.SQLException;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Standard messages and dialogs, so every screen words and behaves the same way.
 * Technical details are never shown to the user; they go to the console only.
 */
public final class Dialogs {

    private Dialogs() {
    }

    @FunctionalInterface
    public interface Query<T> {
        T get() throws SQLException;
    }

    public static void info(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void warn(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Please check", JOptionPane.WARNING_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Asks before an important or destructive action. "Cancel" is the default
     * choice, so pressing Enter by accident never confirms.
     */
    public static boolean confirm(Component parent, String title, String message, String confirmLabel) {

        Object[] options = {confirmLabel, "Cancel"};

        int choice = JOptionPane.showOptionDialog(
                parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, options, options[1]);

        return choice == 0;
    }

    /**
     * Runs an action and turns failures into friendly messages.
     *
     * @return true when the action finished without an error
     */
    public static boolean guard(Component parent, Runnable action) {

        try {
            action.run();
            return true;

        } catch (BusinessException e) {
            warn(parent, e.getMessage());

        } catch (SecurityException e) {
            warn(parent, "You do not have permission to do this.");

        } catch (RuntimeException e) {
            System.err.println("Unexpected error: " + e);
            e.printStackTrace();
            error(parent, "An unexpected problem occurred. Please try again.");
        }

        return false;
    }

    /** Reads from the database; on failure shows a friendly message and returns the fallback. */
    public static <T> T query(Component parent, Query<T> query, T fallback) {

        try {
            return query.get();

        } catch (SQLException e) {
            System.err.println("Database error (SQLState=" + e.getSQLState() + "): " + e.getMessage());
            error(parent, "The data could not be loaded. Please try again.");

        } catch (BusinessException e) {
            warn(parent, e.getMessage());

        } catch (SecurityException e) {
            warn(parent, "You do not have permission to view this.");

        } catch (RuntimeException e) {
            System.err.println("Unexpected error: " + e);
            error(parent, "The data could not be loaded. Please try again.");
        }

        return fallback;
    }

    /** Asks where to save a file. Returns null when cancelled or when overwrite is declined. */
    public static File chooseSave(Component parent, String title, String suggestedName, String extension) {

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setSelectedFile(new File(suggestedName));
        chooser.setFileFilter(new FileNameExtensionFilter(extension.toUpperCase() + " files", extension));

        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File file = chooser.getSelectedFile();

        if (!file.getName().toLowerCase().endsWith("." + extension)) {
            file = new File(file.getParentFile(), file.getName() + "." + extension);
        }

        if (file.exists() && !confirm(parent, "Replace file?",
                "\"" + file.getName() + "\" already exists. Replace it?", "Replace")) {
            return null;
        }

        return file;
    }

    public static File chooseOpen(Component parent, String title, String extension) {

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(extension.toUpperCase() + " files", extension));

        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION
                ? chooser.getSelectedFile()
                : null;
    }
}
