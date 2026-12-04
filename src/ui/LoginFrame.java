package src.ui;

import src.db.SchemaManager;
import src.security.Session;
import src.service.ActivityLogger;
import src.service.AuthService;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.*;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class LoginFrame extends JFrame {

    private JTextField txtUser;
    private JPasswordField txtPass;
    private JCheckBox chkShowPassword;
    private JButton btnLogin;

    // Window size matches the background picture's shape (16:9)
    private static final int WINDOW_WIDTH = 1100;
    private static final int WINDOW_HEIGHT = 620;

    // Looked for next to db.properties first, then on the classpath
    private static final String BACKGROUND_FILE = "images/login_background.jpg";

    // Brute-force protection: temporary lockout after repeated failures
    private static final int MAX_ATTEMPTS_BEFORE_LOCK = 5;
    private static final long BASE_LOCK_MS = 30_000L;
    private static final long MAX_LOCK_MS = 300_000L;
    private static final int MAX_USERNAME_LENGTH = 100;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private int failedAttempts = 0;
    private long lockedUntil = 0L;

    public LoginFrame() {

        // Load the saved theme (light/dark, accent colour ...) before building
        Theme.install();

        setTitle("Stock Overflow - Login");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        createGUI();

        setVisible(true);
    }

    // =====================================================
    // BACKGROUND IMAGE
    // =====================================================

    private static BufferedImage loadBackground() {

        try {

            File file = new File(BACKGROUND_FILE);

            if (file.isFile()) {
                return ImageIO.read(file);
            }

            try (InputStream in =
                         LoginFrame.class.getResourceAsStream("/" + BACKGROUND_FILE)) {

                if (in != null) {
                    return ImageIO.read(in);
                }
            }

        } catch (IOException e) {
            System.err.println("Could not read the login background image.");
        }

        return null;
    }

    /** Smooth down-scaling: halve repeatedly, then one final bicubic step. */
    private static BufferedImage scaleSmooth(
            BufferedImage source, int targetW, int targetH
    ) {

        BufferedImage current = source;
        int w = source.getWidth();
        int h = source.getHeight();

        while (w / 2 >= targetW && h / 2 >= targetH) {

            w /= 2;
            h /= 2;

            current = resizeStep(current, w, h);
        }

        return resizeStep(current, targetW, targetH);
    }

    private static BufferedImage resizeStep(
            BufferedImage src, int w, int h
    ) {

        BufferedImage out =
                new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

        Graphics2D g2 = out.createGraphics();

        g2.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );

        g2.drawImage(src, 0, 0, w, h, null);
        g2.dispose();

        return out;
    }

    /** Paints the picture so it covers the whole window (no stretching). */
    private static class BackgroundPanel extends JPanel {

        private final BufferedImage original = loadBackground();
        private BufferedImage cached;
        private int cachedW = -1;
        private int cachedH = -1;

        BackgroundPanel() {
            super(new GridBagLayout());
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();

            int w = getWidth();
            int h = getHeight();

            if (original == null) {

                // Picture missing: draw a plain navy gradient instead
                g2.setPaint(new GradientPaint(
                        0, 0, new Color(0x0E1424),
                        w, h, new Color(0x24325A)
                ));
                g2.fillRect(0, 0, w, h);
                g2.dispose();
                return;
            }

            if (cached == null || cachedW != w || cachedH != h) {

                double scale = Math.max(
                        w / (double) original.getWidth(),
                        h / (double) original.getHeight()
                );

                int scaledW = (int) Math.ceil(original.getWidth() * scale);
                int scaledH = (int) Math.ceil(original.getHeight() * scale);

                BufferedImage scaled = scaleSmooth(original, scaledW, scaledH);

                int x = (scaledW - w) / 2;
                int y = (scaledH - h) / 2;

                cached = scaled.getSubimage(
                        Math.max(0, x),
                        Math.max(0, y),
                        Math.min(w, scaledW),
                        Math.min(h, scaledH)
                );

                cachedW = w;
                cachedH = h;
            }

            g2.drawImage(cached, 0, 0, null);
            g2.dispose();
        }
    }

    // =====================================================
    // CREATE GUI
    // =====================================================

    private void createGUI() {

        BackgroundPanel background = new BackgroundPanel();

        // -------------------------------------------------
        // Login card (sits on the right, the logo stays visible on the left)
        // -------------------------------------------------

        Ui.Card card = new Ui.Card(null, 22, true);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(34, 36, 30, 36));
        card.setPreferredSize(new Dimension(390, 470));

        JLabel lblTitle = Ui.label("Welcome back", Font.BOLD, 26, Theme.text());

        JLabel lblSubtitle = Ui.label(
                "Sign in to manage your inventory",
                Font.PLAIN, 13, Theme.muted()
        );

        JLabel lblUser = Ui.caption("USERNAME", Theme.muted());

        txtUser = new JTextField();
        Ui.styleField(txtUser);
        txtUser.setFont(Theme.font(Font.PLAIN, 14));
        txtUser.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtUser.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        txtUser.setPreferredSize(new Dimension(100, 42));

        JLabel lblPass = Ui.caption("PASSWORD", Theme.muted());

        txtPass = new JPasswordField();
        Ui.styleField(txtPass);
        txtPass.setFont(Theme.font(Font.PLAIN, 14));
        txtPass.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtPass.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        txtPass.setPreferredSize(new Dimension(100, 42));

        chkShowPassword = Ui.checkBox("Show password");

        // The one important button on this screen uses the accent colour
        btnLogin = new Ui.RoundedButton("LOGIN", Ui.ButtonKind.PRIMARY);
        btnLogin.setFont(Theme.font(Font.BOLD, 14));
        btnLogin.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnLogin.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        btnLogin.setPreferredSize(new Dimension(100, 46));

        JLabel lblRegister = Ui.label(
                "Don't have an account? Register here",
                Font.PLAIN, 12, Theme.muted()
        );

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(6));
        card.add(lblSubtitle);
        card.add(Box.createVerticalStrut(30));
        card.add(lblUser);
        card.add(Box.createVerticalStrut(6));
        card.add(txtUser);
        card.add(Box.createVerticalStrut(18));
        card.add(lblPass);
        card.add(Box.createVerticalStrut(6));
        card.add(txtPass);
        card.add(Box.createVerticalStrut(12));
        card.add(chkShowPassword);
        card.add(Box.createVerticalStrut(24));
        card.add(btnLogin);
        card.add(Box.createVerticalGlue());
        card.add(lblRegister);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.weighty = 1;
        gbc.anchor = GridBagConstraints.EAST;
        gbc.insets = new Insets(0, 0, 0, 70);

        background.add(card, gbc);

        setContentPane(background);

        // =================================================
        // EVENTS
        // =================================================

        btnLogin.addActionListener(
                e -> login()
        );

        txtUser.addActionListener(
                e -> txtPass.requestFocusInWindow()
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

        // =================================================
        // LOCKOUT CHECK
        // =================================================

        long now = System.currentTimeMillis();

        if (now < lockedUntil) {

            long seconds = (lockedUntil - now + 999) / 1000;

            JOptionPane.showMessageDialog(
                    this,
                    "Too many failed attempts.\nPlease wait "
                            + seconds + " second(s) and try again.",
                    "Login Temporarily Locked",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        String username =
                txtUser.getText().trim();

        char[] password =
                txtPass.getPassword();

        try {

            // =============================================
            // VALIDATION
            // =============================================

            if (username.isEmpty()
                    || password.length == 0) {

                JOptionPane.showMessageDialog(
                        this,
                        "Please enter your username and password.",
                        "Login Required",
                        JOptionPane.WARNING_MESSAGE
                );

                return;
            }

            if (username.length() > MAX_USERNAME_LENGTH
                    || password.length > MAX_PASSWORD_LENGTH) {

                loginFailed();

                return;
            }

            // =============================================
            // CHECK THE ACCOUNT (hashed passwords, roles, disabled accounts)
            // =============================================

            AuthService.Result result =
                    new AuthService().authenticate(username, password);

            if (result.status == AuthService.Status.DISABLED) {

                JOptionPane.showMessageDialog(
                        this,
                        "This account has been disabled.\nPlease contact an administrator.",
                        "Account Disabled",
                        JOptionPane.WARNING_MESSAGE
                );

                return;
            }

            if (result.status != AuthService.Status.OK) {

                loginFailed();

                return;
            }

            // =============================================
            // SUCCESS
            // =============================================

            failedAttempts = 0;
            lockedUntil = 0L;

            Session.start(result.user);
            ActivityLogger.log("LOGIN", "Signed in");

            // Close login window and open the application
            dispose();

            new MainFrame();

        } catch (SQLException e) {

            // Details go to the console only, never to the user
            System.err.println(
                    "Login database error (SQLState="
                            + e.getSQLState() + ")"
            );

            JOptionPane.showMessageDialog(
                    this,
                    "A database error occurred. Please try again.",
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } catch (RuntimeException e) {

            // The upgrade message is written for users; other errors stay generic
            String message = e instanceof SchemaManager.UpgradeException
                    ? e.getMessage()
                    : "Unable to connect to the database.\n"
                    + "Check your db.properties settings and make sure MySQL is running.";

            JOptionPane.showMessageDialog(
                    this,
                    message,
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } finally {

            // Do not leave the password sitting in memory
            Arrays.fill(password, '\0');
        }
    }

    // =====================================================
    // FAILED LOGIN HANDLING
    // =====================================================

    private void loginFailed() {

        failedAttempts++;

        if (failedAttempts >= MAX_ATTEMPTS_BEFORE_LOCK) {

            int doublings =
                    Math.min(failedAttempts - MAX_ATTEMPTS_BEFORE_LOCK, 4);

            long lockMs =
                    Math.min(BASE_LOCK_MS << doublings, MAX_LOCK_MS);

            lockedUntil = System.currentTimeMillis() + lockMs;
        }

        JOptionPane.showMessageDialog(
                this,
                "Invalid username or password.",
                "Login Failed",
                JOptionPane.ERROR_MESSAGE
        );

        txtPass.setText("");
        txtPass.requestFocus();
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

