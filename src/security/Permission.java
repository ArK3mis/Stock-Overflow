package src.security;

/** Every action that can be allowed or denied. Roles are just sets of these. */
public enum Permission {
    DASHBOARD_VIEW,
    SALE_CREATE,
    SALE_DISCOUNT,
    SALES_HISTORY_VIEW,
    RECEIPT_VIEW,
    RETURN_PROCESS,
    PRODUCT_VIEW,
    PRODUCT_EDIT,
    LOOKUP_MANAGE,
    STOCK_ALERT_VIEW,
    INVENTORY_LOG_VIEW,
    STOCK_ADJUST,
    REPORT_VIEW,
    REPORT_EXPORT,
    USER_MANAGE,
    ACTIVITY_LOG_VIEW,
    BACKUP_MANAGE,
    STORE_SETTINGS
}
