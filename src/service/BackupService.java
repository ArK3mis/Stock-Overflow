package src.service;

import src.db.DatabaseConnection;
import src.db.SchemaManager;
import src.security.Permission;
import src.security.Session;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Backup and restore of the whole database using plain JDBC (no mysqldump needed).
 *
 * A backup is a text file of SQL: one statement per line, so it can be checked
 * line by line before anything is changed. Restoring replaces every table that
 * is in the file, so a safety copy of the current data is saved first.
 */
public class BackupService {

    private static final String MAGIC = "-- STOCK-OVERFLOW-BACKUP v1";
    private static final int ROWS_PER_INSERT = 100;

    // Only these statement shapes are ever executed from a backup file
    private static final Pattern ALLOWED = Pattern.compile(
            "^(DROP TABLE IF EXISTS `[A-Za-z0-9_]+`"
                    + "|CREATE TABLE `[A-Za-z0-9_]+` .*"
                    + "|INSERT INTO `[A-Za-z0-9_]+` .*"
                    + "|SET FOREIGN_KEY_CHECKS=[01])$",
            Pattern.DOTALL);

    public static class Summary {
        public int tables;
        public long rows;
        public File safetyCopy;     // restore only
    }

    // =====================================================
    // BACKUP
    // =====================================================

    public Summary backup(File file) {

        Session.require(Permission.BACKUP_MANAGE);

        Summary summary = new Summary();

        try (Connection conn = DatabaseConnection.getConnection();
             Writer out = new BufferedWriter(
                     new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {

            conn.setAutoCommit(false);
            conn.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);

            // One consistent picture of the data, even while other people are selling
            try (Statement st = conn.createStatement()) {
                st.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT");
            }

            out.write(MAGIC + "\n");
            out.write("-- Created: " + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "\n");
            out.write("-- This file contains password hashes. Keep it private.\n");
            out.write("SET FOREIGN_KEY_CHECKS=0;\n");

            for (String table : tableNames(conn)) {
                summary.rows += dumpTable(conn, out, table);
                summary.tables++;
            }

            out.write("SET FOREIGN_KEY_CHECKS=1;\n");
            conn.rollback();

        } catch (SQLException e) {
            deleteQuietly(file);
            throw BusinessException.database(e);
        } catch (IOException e) {
            deleteQuietly(file);
            System.err.println("Backup write failed: " + e.getMessage());
            throw new BusinessException("The backup file could not be written. Check the folder and try again.");
        }

        ActivityLogger.log("BACKUP_CREATE",
                "Created a backup (" + summary.tables + " tables, " + summary.rows + " rows)");

        return summary;
    }

    private List<String> tableNames(Connection conn) throws SQLException {

        List<String> names = new ArrayList<>();

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES "
                             + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE' "
                             + "ORDER BY TABLE_NAME")) {

            while (rs.next()) {
                String name = rs.getString(1);
                if (name.matches("[A-Za-z0-9_]+")) {
                    names.add(name);
                }
            }
        }

        return names;
    }

    private long dumpTable(Connection conn, Writer out, String table) throws SQLException, IOException {

        out.write("DROP TABLE IF EXISTS `" + table + "`;\n");

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SHOW CREATE TABLE `" + table + "`")) {

            if (rs.next()) {
                out.write(rs.getString(2).replaceAll("\\s*\\R\\s*", " ") + ";\n");
            }
        }

        long count = 0;

        try (Statement st = conn.createStatement()) {

            st.setFetchSize(Integer.MIN_VALUE);      // stream rows, do not load the whole table

            try (ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "`")) {

                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();

                StringBuilder head = new StringBuilder("INSERT INTO `" + table + "` (");
                for (int c = 1; c <= cols; c++) {
                    head.append(c > 1 ? ", " : "").append('`').append(md.getColumnName(c)).append('`');
                }
                head.append(") VALUES ");

                StringBuilder batch = new StringBuilder();
                int inBatch = 0;

                while (rs.next()) {

                    batch.append(inBatch == 0 ? head : new StringBuilder(", ")).append('(');

                    for (int c = 1; c <= cols; c++) {
                        batch.append(c > 1 ? ", " : "").append(literal(rs, md, c));
                    }

                    batch.append(')');
                    inBatch++;
                    count++;

                    if (inBatch == ROWS_PER_INSERT) {
                        out.write(batch + ";\n");
                        batch.setLength(0);
                        inBatch = 0;
                    }
                }

                if (inBatch > 0) {
                    out.write(batch + ";\n");
                }
            }
        }

        return count;
    }

    private static String literal(ResultSet rs, ResultSetMetaData md, int c) throws SQLException {

        int type = md.getColumnType(c);

        switch (type) {
            case Types.BINARY:
            case Types.VARBINARY:
            case Types.LONGVARBINARY:
            case Types.BLOB: {
                byte[] bytes = rs.getBytes(c);
                if (bytes == null) return "NULL";
                StringBuilder hex = new StringBuilder("X'");
                for (byte b : bytes) hex.append(String.format("%02X", b));
                return hex.append('\'').toString();
            }
            case Types.BIT:
            case Types.BOOLEAN:
            case Types.TINYINT:
            case Types.SMALLINT:
            case Types.INTEGER:
            case Types.BIGINT:
            case Types.DECIMAL:
            case Types.NUMERIC: {
                String text = rs.getString(c);
                return text == null ? "NULL" : text;
            }
            case Types.FLOAT:
            case Types.REAL:
            case Types.DOUBLE: {
                String text = rs.getString(c);
                return text == null ? "NULL" : text;
            }
            default: {
                String text = rs.getString(c);
                return text == null ? "NULL" : quote(text);
            }
        }
    }

    static String quote(String text) {

        StringBuilder sb = new StringBuilder("'");

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            switch (ch) {
                case '\\': sb.append("\\\\"); break;
                case '\'': sb.append("''"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\0': sb.append("\\0"); break;
                case '\u001a': sb.append("\\Z"); break;
                default: sb.append(ch);
            }
        }

        return sb.append('\'').toString();
    }

    // =====================================================
    // RESTORE
    // =====================================================

    /**
     * Checks the file, saves a safety copy of the current data, then replaces
     * the tables with the ones from the file.
     */
    public Summary restore(File file, File safetyCopyFolder) {

        Session.require(Permission.BACKUP_MANAGE);

        List<String> statements = readAndCheck(file);

        Summary summary = new Summary();

        // 1. Safety copy so the restore can itself be undone
        File safety = new File(safetyCopyFolder,
                "before-restore-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".sql");

        backup(safety);
        summary.safetyCopy = safety;

        // 2. Apply
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {

            for (String sql : statements) {

                st.execute(sql);

                if (sql.startsWith("CREATE TABLE")) {
                    summary.tables++;
                } else if (sql.startsWith("INSERT INTO")) {
                    summary.rows += countRows(sql);
                }
            }

            st.execute("SET FOREIGN_KEY_CHECKS=1");

        } catch (SQLException e) {

            System.err.println("Restore failed (SQLState=" + e.getSQLState() + "): " + e.getMessage());

            throw new BusinessException("The restore could not be completed. Your previous data was saved to:\n"
                    + safety.getAbsolutePath() + "\nYou can restore that file to go back.");
        }

        // Older backups may be missing newer columns/tables
        try {
            SchemaManager.recheck();
        } catch (RuntimeException e) {
            throw new BusinessException("The data was restored, but the database could not be upgraded to the "
                    + "latest version. Restart the application and try again.");
        }

        ActivityLogger.log("BACKUP_RESTORE",
                "Restored the database from \"" + file.getName() + "\" (" + summary.tables + " tables)");

        return summary;
    }

    /** Every line must be a known, safe statement. Nothing is executed here. */
    private List<String> readAndCheck(File file) {

        List<String> statements = new ArrayList<>();

        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {

            String first = in.readLine();

            if (first == null || !first.trim().equals(MAGIC)) {
                throw new BusinessException("This is not a Stock Overflow backup file.");
            }

            String line;
            while ((line = in.readLine()) != null) {

                line = line.trim();

                if (line.isEmpty() || line.startsWith("--")) {
                    continue;
                }

                if (!line.endsWith(";")) {
                    throw new BusinessException("The backup file is damaged (incomplete statement).");
                }

                String sql = line.substring(0, line.length() - 1);

                if (!ALLOWED.matcher(sql).matches()) {
                    throw new BusinessException("The backup file contains unexpected content and was not restored.");
                }

                statements.add(sql);
            }

        } catch (IOException e) {
            throw new BusinessException("The backup file could not be read.");
        }

        if (statements.isEmpty()) {
            throw new BusinessException("The backup file is empty.");
        }

        return statements;
    }

    private static int countRows(String insert) {
        // rows are separated by "), (" in the VALUES list; good enough for a progress summary
        int count = 1;
        int idx = insert.indexOf(" VALUES ");
        while ((idx = insert.indexOf("), (", idx + 1)) >= 0) count++;
        return count;
    }

    private static void deleteQuietly(File f) {
        try {
            if (f.exists()) f.delete();
        } catch (SecurityException ignored) {
            // nothing else to do
        }
    }
}
