# Stock Overflow - Security Review

## Fixed in code
1. Hard-coded database login (`Kenzo` / `12345`) removed from `DatabaseConnection.java`. Credentials now come from `db.properties` (git-ignored) or `STOCK_DB_*` environment variables.
2. Old compiled `.class` files containing the credentials were deleted and `bin/` was rebuilt clean.
3. Passwords were compared in plaintext. Now salted PBKDF2-HMAC-SHA256 (600,000 iterations, constant-time compare). Old plaintext rows still log in once and are upgraded automatically.
4. Added login lockout (5 failures, then 30s, doubling up to 5 min) and equal-time handling for unknown users.
5. Database/internal error text no longer shown in dialogs (login, product save, search). Details go to the console only.
6. Input limits on product name, unit, price and quantity, plus control-character rejection.
7. LIKE wildcards (`%`, `_`) escaped in `ProductDAO.searchProducts`.
8. Database connection can be set to require TLS via `db.sslMode`.
9. Added `src/security/HashPassword.java` to create hashes for new users.

## Checked and fine
- All SQL uses PreparedStatement with bound parameters (no SQL injection found).
- No file access, command execution or deserialization in the code.

## You still need to do
- Change the MySQL password for `Kenzo` (the old one was in the project files) and use an account limited to this database.
- Make sure `users.password` is VARCHAR(255): `ALTER TABLE users MODIFY password VARCHAR(255) NOT NULL;`
- Replace `lib/mysql-connector-j-9.1.0.jar` with the latest patched Connector/J (9.1.0 is affected by CVE-2025-21548).
- Roles now exist (Administrator, Manager, Cashier). Create a separate Cashier/Manager account for each person in Reports & Administration > User Management, and keep the Administrator account for yourself.
- The database account needs CREATE, ALTER and INDEX permission (the app upgrades the schema on first sign-in), and DROP for Backup & Restore.
