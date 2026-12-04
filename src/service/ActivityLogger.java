package src.service;

import src.dao.ActivityLogDAO;
import src.db.DatabaseConnection;
import src.model.User;
import src.security.Session;

import java.sql.Connection;
import java.sql.SQLException;

/** One place to record important actions in the activity log. */
public final class ActivityLogger {

    private static final ActivityLogDAO DAO = new ActivityLogDAO();

    private ActivityLogger() {
    }

    /** Joins the caller's transaction: the log is saved only if the action itself is saved. */
    public static void log(Connection conn, String action, String details) throws SQLException {

        User u = Session.user();

        DAO.insert(conn, u == null ? null : u.getId(), u == null ? "system" : u.getUsername(), action, details);
    }

    /** Stand-alone log entry. A logging problem never stops the user's work. */
    public static void log(String action, String details) {

        try (Connection conn = DatabaseConnection.getConnection()) {
            log(conn, action, details);
        } catch (SQLException | RuntimeException e) {
            System.err.println("Could not write activity log: " + e.getMessage());
        }
    }

    /** For events before anyone is signed in (failed logins). */
    public static void logAs(Integer userId, String username, String action, String details) {

        try (Connection conn = DatabaseConnection.getConnection()) {
            DAO.insert(conn, userId, username, action, details);
        } catch (SQLException | RuntimeException e) {
            System.err.println("Could not write activity log: " + e.getMessage());
        }
    }
}
