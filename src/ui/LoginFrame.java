
package src.ui;

import src.db.DatabaseConnection;

import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class LoginFrame extends JFrame {

    private JTextField txtUser;
    private JPasswordField txtPass;
    private JCheckBox chkShowPassword;
    private JButton btnLogin;

    public LoginFrame() {

        setTitle("E-Commerce System - Login");
        setSize(420, 380);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        createGUI();

        setVisible(true);
    }

    // =====================================================
    // CREATE GUI
    // =====================================================

    private void createGUI() {

        JPanel panel = new JPanel();

        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(
                BorderFactory.createEmptyBorder(
                        30, 50, 30, 50
                )
        );

        // =================================================
        // TITLE
        // =================================================

        JLabel lblTitle =
                new JLabel("E-Commerce System");

        lblTitle.setFont(
                new Font("Arial", Font.BOLD, 24)
        );

        lblTitle.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        // =================================================
        // SUBTITLE
        // =================================================

        JLabel lblSubtitle =
                new JLabel("Login to your account");

        lblSubtitle.setFont(
                new Font("Arial", Font.PLAIN, 14)
        );

        lblSubtitle.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        // =================================================
        // USERNAME
        // =================================================

        JLabel lblUser =
                new JLabel("Username");

        lblUser.setFont(
                new Font("Arial", Font.BOLD, 14)
        );

        lblUser.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        txtUser = new JTextField();

        txtUser.setFont(
                new Font("Arial", Font.PLAIN, 15)
        );

        txtUser.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        35
                )
        );

        // =================================================
        // PASSWORD
        // =================================================

        JLabel lblPass =
                new JLabel("Password");

        lblPass.setFont(
                new Font("Arial", Font.BOLD, 14)
        );

        lblPass.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        txtPass = new JPasswordField();

        txtPass.setFont(
                new Font("Arial", Font.PLAIN, 15)
        );

        txtPass.setMaximumSize(
                new Dimension(
                        Integer.MAX_VALUE,
                        35
                )
        );

        // =================================================
        // SHOW PASSWORD
        // =================================================

        chkShowPassword =
                new JCheckBox("Show Password");

        chkShowPassword.setFont(
                new Font("Arial", Font.PLAIN, 13)
        );

        chkShowPassword.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        // =================================================
        // LOGIN BUTTON
        // =================================================

        btnLogin =
                new JButton("LOGIN");

        btnLogin.setFont(
                new Font("Arial", Font.BOLD, 14)
        );

        btnLogin.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        btnLogin.setPreferredSize(
                new Dimension(150, 40)
        );

        // =================================================
        // REGISTER TEXT
        // =================================================

        JLabel lblRegister =
                new JLabel("Don't have an account? Register here");

        lblRegister.setFont(
                new Font("Arial", Font.PLAIN, 12)
        );

        lblRegister.setAlignmentX(
                Component.CENTER_ALIGNMENT
        );

        // =================================================
        // ADD COMPONENTS
        // =================================================

        panel.add(lblTitle);

        panel.add(
                Box.createVerticalStrut(50)
        );

        panel.add(lblSubtitle);

        panel.add(
                Box.createVerticalStrut(25)
        );

        panel.add(lblUser);

        panel.add(
                Box.createVerticalStrut(5)
        );

        panel.add(txtUser);

        panel.add(
                Box.createVerticalStrut(15)
        );

        panel.add(lblPass);

        panel.add(
                Box.createVerticalStrut(5)
        );

        panel.add(txtPass);

        panel.add(
                Box.createVerticalStrut(5)
        );

        panel.add(chkShowPassword);

        panel.add(
                Box.createVerticalStrut(15)
        );

        panel.add(btnLogin);

        panel.add(
                Box.createVerticalStrut(15)
        );

        panel.add(lblRegister);

        add(panel);

        // =================================================
        // EVENTS
        // =================================================

        btnLogin.addActionListener(
                e -> login()
        );

        txtPass.addActionListener(
                e -> login()
        );

        chkShowPassword.addActionListener(
                e -> {

                    if (chkShowPassword.isSelected()) {

                        txtPass.setEchoChar((char) 0);

                    } else {

                        txtPass.setEchoChar('•');
                    }
                }
        );
    }

    // =====================================================
    // LOGIN
    // =====================================================

    private void login() {

        String username =
                txtUser.getText().trim();

        String password =
                new String(
                        txtPass.getPassword()
                );

        // =================================================
        // VALIDATION
        // =================================================

        if (username.isEmpty()
                || password.isEmpty()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Please enter your username and password.",
                    "Login Required",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        // =================================================
        // DATABASE CONNECTION
        // =================================================

        try (
                Connection conn =
                        DatabaseConnection.getConnection()
        ) {

            if (conn == null) {

                JOptionPane.showMessageDialog(
                        this,
                        "Unable to connect to the database.",
                        "Database Error",
                        JOptionPane.ERROR_MESSAGE
                );

                return;
            }

            // =================================================
            // SQL QUERY
            // =================================================

            String sql =
                    "SELECT id, username "
                    + "FROM users "
                    + "WHERE username = ? "
                    + "AND password = ?";

            // =================================================
            // PREPARED STATEMENT
            // =================================================

            try (
                    PreparedStatement ps =
                            conn.prepareStatement(sql)
            ) {

                ps.setString(1, username);
                ps.setString(2, password);

                // =================================================
                // EXECUTE QUERY
                // =================================================

                try (
                        ResultSet rs =
                                ps.executeQuery()
                ) {

                    if (rs.next()) {

                        JOptionPane.showMessageDialog(
                                this,
                                "Welcome, " + username + "!",
                                "Login Successful",
                                JOptionPane.INFORMATION_MESSAGE
                        );

                        // Close login window
                        dispose();

                        // Open product management
                        new ProductFrame();

                    } else {

                        JOptionPane.showMessageDialog(
                                this,
                                "Invalid username or password.",
                                "Login Failed",
                                JOptionPane.ERROR_MESSAGE
                        );

                        txtPass.setText("");
                        txtPass.requestFocus();
                    }
                }
            }

        } catch (SQLException e) {

            JOptionPane.showMessageDialog(
                    this,
                    "A database error occurred:\n"
                            + e.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE
            );

            e.printStackTrace();
        }
    }

    // =====================================================
    // MAIN
    // =====================================================

    public static void main(String[] args) {

        SwingUtilities.invokeLater(
                () -> new LoginFrame()
        );
    }
}

