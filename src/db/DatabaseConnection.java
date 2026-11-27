package src.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Opens connections to the Stock Overflow database.
 *
 * Credentials are NOT stored in the source code. They are read from:
 *   1. Environment variables: STOCK_DB_URL, STOCK_DB_USER, STOCK_DB_PASSWORD, STOCK_DB_SSL_MODE
 *   2. A local file named "db.properties" in the folder the app is started from
 *      (copy db.properties.example to db.properties and fill it in).
 *
 * Environment variables win over the file. Never commit db.properties.
 */
public class DatabaseConnection {

    private static final String CONFIG_FILE = "db.properties";
    private static final String DEFAULT_URL = "jdbc:mysql://127.0.0.1:3306/ecommerce_db";
    private static final String DEFAULT_SSL_MODE = "PREFERRED";

    private static Properties fileConfig;

    private static synchronized Properties fileConfig() {
        if (fileConfig == null) {
            fileConfig = new Properties();
            Path path = Paths.get(CONFIG_FILE);
            if (Files.isRegularFile(path)) {
                try (InputStream in = Files.newInputStream(path)) {
                    fileConfig.load(in);
                } catch (IOException e) {
                    System.err.println("Could not read " + CONFIG_FILE + ".");
                }
            }
        }
        return fileConfig;
    }

    private static String setting(String envName, String propName, String defaultValue) {
        String value = System.getenv(envName);
        if (value == null || value.isEmpty()) {
            value = fileConfig().getProperty(propName);
        }
        if (value == null || value.isEmpty()) {
            return defaultValue;
        }
        return value;
    }

    public static Connection getConnection() {

        String url = setting("STOCK_DB_URL", "db.url", DEFAULT_URL);
        String user = setting("STOCK_DB_USER", "db.user", null);
        String password = setting("STOCK_DB_PASSWORD", "db.password", null);
        String sslMode = setting("STOCK_DB_SSL_MODE", "db.sslMode", DEFAULT_SSL_MODE);

        if (user == null || password == null) {
            System.err.println("Database credentials are not configured. "
                    + "Copy db.properties.example to db.properties and fill it in, "
                    + "or set STOCK_DB_USER and STOCK_DB_PASSWORD.");
            throw new IllegalStateException("Database credentials are not configured.");
        }

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");

            Properties props = new Properties();
            props.setProperty("user", user);
            props.setProperty("password", password);
            props.setProperty("sslMode", sslMode);
            props.setProperty("allowPublicKeyRetrieval", "false");

            return DriverManager.getConnection(url, props);

        } catch (ClassNotFoundException | SQLException e) {

            // Log the reason for the developer, but never show it to the user.
            System.err.println("Database connection failed: " + e.getMessage());

            throw new RuntimeException("Database connection failed.");
        }
    }
}
