package src.service;

import src.dao.SettingsDAO;
import src.db.Db;
import src.security.Permission;
import src.security.Session;
import src.util.Validation;

import java.sql.SQLException;

/** Store details printed on receipts (shared by every computer using the database). */
public class SettingsService {

    public static class StoreInfo {
        public String name = "Stock Overflow";
        public String address = "";
        public String footer = "Thank you for your purchase!";
    }

    private final SettingsDAO dao = new SettingsDAO();

    public StoreInfo loadStoreInfo() {
        StoreInfo s = new StoreInfo();
        s.name = dao.get("store_name", s.name);
        s.address = dao.get("store_address", s.address);
        s.footer = dao.get("receipt_footer", s.footer);
        return s;
    }

    public void saveStoreInfo(StoreInfo info) {

        Session.require(Permission.STORE_SETTINGS);

        String error = Validation.text(info.name, "Store name", 60, true);
        if (error == null) error = Validation.text(info.address, "Address", 120, false);
        if (error == null) error = Validation.text(info.footer, "Receipt message", 120, false);
        if (error != null) {
            throw new BusinessException(error);
        }

        try {
            Db.transaction(conn -> {
                dao.set(conn, "store_name", info.name.trim());
                dao.set(conn, "store_address", info.address == null ? "" : info.address.trim());
                dao.set(conn, "receipt_footer", info.footer == null ? "" : info.footer.trim());
                ActivityLogger.log(conn, "SETTINGS_UPDATE", "Updated store details for receipts");
                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }
}
