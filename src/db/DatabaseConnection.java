package src.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL =
            "jdbc:mysql://127.0.0.1:3306/ecommerce_db";

    private static final String USER = "Kenzo";
    private static final String PASSWORD = "12345";

    public static Connection getConnection() {

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");

            Connection conn = DriverManager.getConnection(
                    URL,
                    USER,
                    PASSWORD
            );

            System.out.println("Database connected successfully!");

            return conn;

        } catch (ClassNotFoundException | SQLException e) {

            System.err.println("Database connection failed!");
            e.printStackTrace();

            throw new RuntimeException(e);
        }
    }
}