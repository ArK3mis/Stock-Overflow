# Stock Overflow

Java Swing + JDBC + MySQL inventory and sales system. Java only.

## Run
1. Copy `db.properties.example` to `db.properties` and fill in your MySQL login (or set `STOCK_DB_*` variables).
2. Start from the project folder (so `db.properties` and `images/` are found): `src.Main` (or `src.ui.LoginFrame`).
3. First sign-in upgrades the database automatically (adds tables/columns only; nothing is deleted).
   Existing accounts become **Administrators**; plain-text passwords are converted to secure hashes on first use.

## Project layout
```
src/
  Main.java                 entry point
  db/ dao/ model/           database access (prepared statements, transactions)
  security/ service/        roles, sessions, business rules, backup, reports
  util/                     validation, money, preferences
  ui/                       Theme, Icons, Ui (shared custom Swing components), MainFrame, LoginFrame
  ui/pages/
    dashboard/  sales/  inventory/  admin/  settings/     one folder per sidebar section
docs/SECURITY_NOTES.md      security notes
images/                     login background
lib/                        MySQL JDBC driver
```
Compile: `javac -encoding UTF-8 -cp "lib/*" -d bin $(find src -name "*.java")`
Run (from this folder): `java -cp "bin:lib/*" src.Main` (use `;` instead of `:` on Windows).

## Look and feel
All drawing is Java Swing/Java2D (no images or CSS for the UI). Cards use a glass look: translucent fill, soft sheen, bright edge and shadow, over a gradient background that follows the accent color. Colors follow a 60/30/10 split:
60% background and cards, 30% sidebar and table headers, 10% accent on important buttons.
In Settings > Appearance, **Background color** chooses *Match accent* (background, sidebar and headers are tinted
from the accent color) or *Classic navy* (fixed neutral navy). Light or dark mode works with both.

## Menu
| Section | Screens |
|---|---|
| Dashboard | Sales overview, sales performance (daily/weekly/monthly chart), inventory overview, top sellers, recent sales |
| Sales Management | New Sale, Sales History, Receipts (print / PDF), Returns & Refunds (lists every sale from the last 7 days; older sales cannot be refunded) |
| Inventory Management | Products (archive instead of delete), Categories, Brands, Suppliers, Stock Alerts, Inventory Logs |
| Reports & Administration | Sales Reports, Export Reports (CSV / PDF), User Management, Activity Logs, Backup & Restore |
| Settings | Appearance (light/dark, accent, text size, row height), Account, Preferences |

## Roles
- **Administrator**: everything.
- **Manager**: sales, discounts, returns, products, stock, reports, exports.
- **Cashier**: new sales, history, receipts, view products and alerts.

## Database changes (all additive)
- `users`: `full_name`, `role`, `active`, `created_at`, `last_login`; `password` widened to VARCHAR(255)
- `products`: `cost_price`, `reorder_level`, `archived`, `archived_at`; table converted to InnoDB
- `suppliers`: `phone`, `email`
- New tables: `sales`, `sale_items`, `sale_returns`, `sale_return_items`, `inventory_logs`, `activity_logs`, `app_settings`

Revenue = sales after discounts and refunds. Cost price is no longer entered in Products or shown in reports (the `cost_price` / `unit_cost` columns stay in the database, unused, so no data is lost).
