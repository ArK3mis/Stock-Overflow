package src.service;

import src.dao.UserDAO;
import src.db.DatabaseConnection;
import src.db.SchemaManager;
import src.model.User;
import src.security.PasswordUtil;

import java.sql.Connection;
import java.sql.SQLException;

/** Sign-in: password check, legacy-password upgrade, account status. */
public class AuthService {

    public enum Status { OK, INVALID, DISABLED }

    public static class Result {
        public final Status status;
        public final User user;

        Result(Status status, User user) {
            this.status = status;
            this.user = user;
        }
    }

    private final UserDAO users = new UserDAO();

    /**
     * Upgrades the database if needed, then checks the credentials.
     * Throws SQLException / RuntimeException for connection problems
     * (the login screen turns those into friendly messages).
     */
    public Result authenticate(String username, char[] password) throws SQLException {

        SchemaManager.ensureSchema();

        try (Connection conn = DatabaseConnection.getConnection()) {

            UserDAO.Credentials c = users.findCredentials(conn, username);

            boolean ok;
            boolean needsUpgrade = false;

            if (c == null) {

                // Unknown user: spend the same time as a real check
                PasswordUtil.verifyDummy(password);
                ok = false;

            } else if (PasswordUtil.isHashed(c.storedPassword)) {

                ok = PasswordUtil.verify(password, c.storedPassword);

            } else {

                // Old plaintext row: accept once, then store a hash
                ok = PasswordUtil.legacyEquals(password, c.storedPassword);
                needsUpgrade = ok;
            }

            if (!ok) {
                ActivityLogger.logAs(c == null ? null : c.id, shorten(username), "LOGIN_FAILED",
                        "Wrong username or password");
                return new Result(Status.INVALID, null);
            }

            if (!c.active) {
                ActivityLogger.logAs(c.id, shorten(username), "LOGIN_BLOCKED", "Disabled account tried to sign in");
                return new Result(Status.DISABLED, null);
            }

            if (needsUpgrade) {
                try {
                    users.updatePassword(conn, c.id, PasswordUtil.hash(password));
                } catch (SQLException e) {
                    System.err.println("Could not save the password hash for user id " + c.id);
                }
            }

            users.touchLastLogin(conn, c.id);

            User user = users.findById(conn, c.id);

            return new Result(Status.OK, user);
        }
    }

    private static String shorten(String s) {
        return s == null ? "" : (s.length() > 50 ? s.substring(0, 50) : s);
    }
}
