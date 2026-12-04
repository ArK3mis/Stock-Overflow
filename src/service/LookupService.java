package src.service;

import src.dao.LookupDAO;
import src.dao.LookupDAO.Kind;
import src.db.Db;
import src.security.Permission;
import src.security.Session;
import src.util.Validation;

import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Categories, brands and suppliers: add, rename and remove.
 * An entry that products still use can never be removed.
 */
public class LookupService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final Kind kind;
    private final LookupDAO dao;

    public LookupService(Kind kind) {
        this.kind = kind;
        this.dao = new LookupDAO(kind);
    }

    public List<LookupDAO.Row> list() {

        Session.require(Permission.PRODUCT_VIEW);

        try {
            return dao.findAll();
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    /** @return the new id */
    public int add(String name, String phone, String email) {

        Session.require(Permission.LOOKUP_MANAGE);

        String[] clean = validate(name, phone, email);

        try {
            return Db.transaction(conn -> {

                if (dao.nameExists(conn, clean[0], 0)) {
                    throw new BusinessException("A " + kind.label.toLowerCase() + " named \""
                            + clean[0] + "\" already exists.");
                }

                int id = dao.insert(conn, clean[0], clean[1], clean[2]);

                ActivityLogger.log(conn, "LOOKUP_ADD",
                        "Added " + kind.label.toLowerCase() + " #" + id + " \"" + clean[0] + "\"");

                return id;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    public void update(int id, String name, String phone, String email) {

        Session.require(Permission.LOOKUP_MANAGE);

        String[] clean = validate(name, phone, email);

        try {
            Db.transaction(conn -> {

                if (dao.nameExists(conn, clean[0], id)) {
                    throw new BusinessException("A " + kind.label.toLowerCase() + " named \""
                            + clean[0] + "\" already exists.");
                }

                dao.update(conn, id, clean[0], clean[1], clean[2]);

                ActivityLogger.log(conn, "LOOKUP_EDIT",
                        "Updated " + kind.label.toLowerCase() + " #" + id + " to \"" + clean[0] + "\"");

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    public void delete(int id, String name) {

        Session.require(Permission.LOOKUP_MANAGE);

        try {
            Db.transaction(conn -> {

                int uses = dao.usageCount(conn, id);

                if (uses > 0) {
                    throw new BusinessException("This " + kind.label.toLowerCase() + " is used by "
                            + uses + " product(s), so it cannot be deleted.");
                }

                dao.delete(conn, id);

                ActivityLogger.log(conn, "LOOKUP_DELETE",
                        "Deleted " + kind.label.toLowerCase() + " #" + id + " \"" + name + "\"");

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    // -----------------------------------------------------

    private String[] validate(String name, String phone, String email) {

        String error = Validation.text(name, kind.label + " name", 100, true);
        if (error != null) {
            throw new BusinessException(error);
        }

        String cleanPhone = null;
        String cleanEmail = null;

        if (kind == Kind.SUPPLIER) {

            error = Validation.text(phone, "Phone", 50, false);
            if (error == null) error = Validation.text(email, "Email", 100, false);
            if (error != null) {
                throw new BusinessException(error);
            }

            cleanPhone = blankToNull(phone);
            cleanEmail = blankToNull(email);

            if (cleanEmail != null && !EMAIL.matcher(cleanEmail).matches()) {
                throw new BusinessException("Please enter a valid email address.");
            }
        }

        return new String[]{name.trim(), cleanPhone, cleanEmail};
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }
}
