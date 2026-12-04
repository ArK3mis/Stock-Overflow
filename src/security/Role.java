package src.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Role-based access control: what each kind of account may do. */
public enum Role {

    ADMIN("Administrator",
            EnumSet.allOf(Permission.class)),

    MANAGER("Manager",
            EnumSet.of(
                    Permission.DASHBOARD_VIEW,
                    Permission.SALE_CREATE, Permission.SALE_DISCOUNT,
                    Permission.SALES_HISTORY_VIEW, Permission.RECEIPT_VIEW,
                    Permission.RETURN_PROCESS,
                    Permission.PRODUCT_VIEW, Permission.PRODUCT_EDIT,
                    Permission.LOOKUP_MANAGE,
                    Permission.STOCK_ALERT_VIEW,
                    Permission.INVENTORY_LOG_VIEW, Permission.STOCK_ADJUST,
                    Permission.REPORT_VIEW, Permission.REPORT_EXPORT)),

    CASHIER("Cashier",
            EnumSet.of(
                    Permission.DASHBOARD_VIEW,
                    Permission.SALE_CREATE,
                    Permission.SALES_HISTORY_VIEW, Permission.RECEIPT_VIEW,
                    Permission.PRODUCT_VIEW,
                    Permission.STOCK_ALERT_VIEW));

    public final String label;
    private final Set<Permission> permissions;

    Role(String label, Set<Permission> permissions) {
        this.label = label;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }

    /** Unknown or damaged values fall back to the least-privileged role. */
    public static Role fromDb(String value) {
        try {
            return Role.valueOf(value == null ? "" : value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return CASHIER;
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
