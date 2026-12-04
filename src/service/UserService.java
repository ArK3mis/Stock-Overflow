package src.service;

import src.dao.UserDAO;
import src.db.Db;
import src.model.User;
import src.security.PasswordUtil;
import src.security.Permission;
import src.security.Role;
import src.security.Session;
import src.util.Validation;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/** Accounts and passwords. Passwords are hashed (PBKDF2) and never stored or logged in plain text. */
public class UserService {

    private final UserDAO users = new UserDAO();

    public List<User> listUsers() {
        Session.require(Permission.USER_MANAGE);
        return users.findAll();
    }

    public int createUser(String username, String fullName, Role role, char[] password) {

        Session.require(Permission.USER_MANAGE);

        try {
            String error = Validation.username(username);
            if (error == null) error = Validation.text(fullName, "Full name", 100, true);
            if (error == null) error = Validation.password(password);
            if (error != null) {
                throw new BusinessException(error);
            }
            if (role == null) {
                throw new BusinessException("Please choose a role.");
            }

            final String name = username.trim();
            final String hash = PasswordUtil.hash(password);

            return Db.transaction(conn -> {

                if (users.usernameExists(conn, name)) {
                    throw new BusinessException("That username is already taken.");
                }

                int id = users.insert(conn, name, fullName.trim(), role, hash);

                ActivityLogger.log(conn, "USER_CREATE", "Created account \"" + name + "\" as " + role.label);

                return id;
            });

        } catch (SQLException e) {
            throw BusinessException.database(e);
        } finally {
            wipe(password);
        }
    }

    public void updateUser(int userId, String fullName, Role role, boolean active) {

        Session.require(Permission.USER_MANAGE);

        String error = Validation.text(fullName, "Full name", 100, true);
        if (error != null) {
            throw new BusinessException(error);
        }

        User me = Session.user();

        try {
            Db.transaction(conn -> {

                User target = users.findById(conn, userId);
                if (target == null) {
                    throw new BusinessException("This account no longer exists.");
                }

                if (me.getId() == userId && (role != target.getRole() || !active)) {
                    throw new BusinessException("You cannot change your own role or disable your own account.");
                }

                boolean losesAdmin = target.getRole() == Role.ADMIN && target.isActive()
                        && (role != Role.ADMIN || !active);

                if (losesAdmin && users.countActiveAdminsForUpdate(conn) <= 1) {
                    throw new BusinessException("There must be at least one active administrator.");
                }

                users.updateProfile(conn, userId, fullName.trim(), role, active);

                ActivityLogger.log(conn, "USER_UPDATE", "Updated account \"" + target.getUsername() + "\": role "
                        + role.label + ", " + (active ? "active" : "disabled"));

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    /** Administrator sets a new password for someone else. */
    public void resetPassword(int userId, char[] newPassword) {

        Session.require(Permission.USER_MANAGE);

        try {
            String error = Validation.password(newPassword);
            if (error != null) {
                throw new BusinessException(error);
            }

            final String hash = PasswordUtil.hash(newPassword);

            Db.transaction(conn -> {

                User target = users.findById(conn, userId);
                if (target == null) {
                    throw new BusinessException("This account no longer exists.");
                }

                users.updatePassword(conn, userId, hash);
                ActivityLogger.log(conn, "USER_PASSWORD_RESET", "Reset password of \"" + target.getUsername() + "\"");
                return null;
            });

        } catch (SQLException e) {
            throw BusinessException.database(e);
        } finally {
            wipe(newPassword);
        }
    }

    /** Any signed-in user changes their own password (must know the current one). */
    public void changeOwnPassword(char[] current, char[] newPassword) {

        User me = Session.user();
        if (me == null) {
            throw new SecurityException("Please sign in again.");
        }

        try {
            String error = Validation.password(newPassword);
            if (error != null) {
                throw new BusinessException(error);
            }

            final String hash = PasswordUtil.hash(newPassword);

            Db.transaction(conn -> {

                String stored = users.getPasswordHash(conn, me.getId());

                if (!PasswordUtil.verify(current, stored)) {
                    throw new BusinessException("The current password is not correct.");
                }

                users.updatePassword(conn, me.getId(), hash);
                ActivityLogger.log(conn, "PASSWORD_CHANGE", "Changed own password");
                return null;
            });

        } catch (SQLException e) {
            throw BusinessException.database(e);
        } finally {
            wipe(current);
            wipe(newPassword);
        }
    }

    public void updateOwnName(String fullName) {

        User me = Session.user();

        String error = Validation.text(fullName, "Full name", 100, true);
        if (error != null) {
            throw new BusinessException(error);
        }

        try {
            Db.transaction(conn -> {
                users.updateProfile(conn, me.getId(), fullName.trim(), me.getRole(), true);
                ActivityLogger.log(conn, "PROFILE_UPDATE", "Changed own display name");
                return null;
            });
            me.setFullName(fullName.trim());
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    private static void wipe(char[] chars) {
        if (chars != null) {
            Arrays.fill(chars, '\0');
        }
    }
}
