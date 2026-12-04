package src.service;

import java.sql.SQLException;

/**
 * A problem the user can understand and fix (not enough stock, invalid input ...).
 * The message is safe to show on screen.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    /**
     * Converts a database error into a safe message. The real reason is only
     * written to the console for the developer, never shown to the user.
     */
    public static BusinessException database(SQLException e) {
        System.err.println("Database error (SQLState=" + e.getSQLState() + "): " + e.getMessage());
        return new BusinessException("A database error occurred. Please try again.");
    }
}
