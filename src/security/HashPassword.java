package src.security;

import java.io.Console;
import java.util.Scanner;

/**
 * Small helper to create a password hash for a new user row.
 *
 * Run it, type the password, then paste the printed value into users.password:
 *   INSERT INTO users(username, password) VALUES('admin', '<printed hash>');
 */
public class HashPassword {

    @SuppressWarnings("resource") // System.in must stay open
    public static void main(String[] args) {
        char[] password;
        Console console = System.console();

        if (console != null) {
            password = console.readPassword("New password: ");
        } else {
            System.out.print("New password (will be visible): ");
            password = new Scanner(System.in).nextLine().toCharArray();
        }

        if (password == null || password.length < 8) {
            System.err.println("Use at least 8 characters.");
            return;
        }

        System.out.println(PasswordUtil.hash(password));
    }
}
