package src.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Runs several SQL steps as ONE database transaction:
 * everything is saved together, or nothing is saved at all.
 */
public final class Db {

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection conn) throws SQLException;
    }

    private Db() {
    }

    /**
     * Opens a connection, runs the work, commits. If anything fails
     * (SQL error or any RuntimeException such as a business-rule rejection)
     * the transaction is rolled back and the exception is passed on.
     */
    public static <T> T transaction(Work<T> work) throws SQLException {

        try (Connection conn = DatabaseConnection.getConnection()) {

            boolean previous = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                T result = work.run(conn);
                conn.commit();
                return result;

            } catch (SQLException | RuntimeException e) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    System.err.println("Rollback failed: " + rollbackError.getMessage());
                }

                throw e;

            } finally {
                try {
                    conn.setAutoCommit(previous);
                } catch (SQLException ignored) {
                    // connection is closed right after this anyway
                }
            }
        }
    }

    /** Runs a read-only piece of work on a fresh connection. */
    public static <T> T read(Work<T> work) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return work.run(conn);
        }
    }
}
