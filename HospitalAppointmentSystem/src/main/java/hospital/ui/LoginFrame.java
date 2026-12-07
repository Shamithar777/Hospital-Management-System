package hospital.ui;

import hospital.db.DatabaseManager;
import hospital.service.AuthService;
import hospital.ui.components.ModernButton;
import hospital.ui.components.ModernCard;
import hospital.ui.components.ModernTextField;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * HAMS 3.0 role-based login screen with DesignTokens, BCrypt verification,
 * show/hide password toggle, and 5-attempt 30-second lockout.
 */
public class LoginFrame extends JFrame {
    private final AuthService authService = new AuthService();

    private ModernTextField usernameField;
    private JPasswordField passwordField;
    private JCheckBox showPasswordCheck;
    private ModernButton loginButton;
    private JLabel messageLabel;
    private Timer lockoutTimer;
    private int lockoutSeconds;

    public LoginFrame() {
        setTitle("HAMS 3.0 – Enterprise Hospital Management System");
        setSize(560, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(DesignTokens.bgMain());

        // Header
        JPanel header = new JPanel(new GridLayout(3, 1, 0, 3));
        header.setBackground(DesignTokens.bgSidebar());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, DesignTokens.border()),
                new EmptyBorder(22, 20, 22, 20)));

        JLabel title = new JLabel("HAMS 3.0",
                AppIcons.of(AppIcons.Type.HOSPITAL, 26, DesignTokens.primary()),
                SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setForeground(DesignTokens.textMain());

        JLabel sub = new JLabel("INTELLIGENT HOSPITAL MANAGEMENT & APPOINTMENT SYSTEM", SwingConstants.CENTER);
        sub.setFont(DesignTokens.FONT_CAPTION_BOLD);
        sub.setForeground(DesignTokens.primary());

        JLabel engine = new JLabel("Database Engine: " + DatabaseManager.getInstance().getEngineLabel(), SwingConstants.CENTER);
        engine.setFont(DesignTokens.FONT_CAPTION);
        engine.setForeground(DesignTokens.textSecondary());

        header.add(title);
        header.add(sub);
        header.add(engine);

        // Card
        ModernCard card = new ModernCard(new GridBagLayout());
        card.setAccentStripe(DesignTokens.primary());
        card.setBorder(new EmptyBorder(24, 30, 22, 30));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(7, 6, 7, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel welcome = new JLabel("Sign in to HAMS 3.0");
        welcome.setFont(DesignTokens.FONT_H1);
        welcome.setForeground(DesignTokens.textMain());
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        card.add(welcome, c);

        usernameField = new ModernTextField(18, "Enter username");
        passwordField = new JPasswordField(18);
        passwordField.setPreferredSize(new Dimension(220, 34));
        final char defaultEcho = passwordField.getEchoChar();

        c.gridwidth = 1;
        JLabel uLbl = new JLabel("Username");
        uLbl.setForeground(DesignTokens.textSecondary());
        uLbl.setFont(DesignTokens.FONT_BODY_BOLD);
        JLabel pLbl = new JLabel("Password");
        pLbl.setForeground(DesignTokens.textSecondary());
        pLbl.setFont(DesignTokens.FONT_BODY_BOLD);

        c.gridy = 1; c.gridx = 0; card.add(uLbl, c);
        c.gridx = 1; card.add(usernameField, c);
        c.gridy = 2; c.gridx = 0; card.add(pLbl, c);
        c.gridx = 1; card.add(passwordField, c);

        showPasswordCheck = new JCheckBox("Show password");
        showPasswordCheck.setOpaque(false);
        showPasswordCheck.setForeground(DesignTokens.textSecondary());
        showPasswordCheck.addActionListener(e ->
                passwordField.setEchoChar(showPasswordCheck.isSelected() ? (char) 0 : defaultEcho));
        c.gridy = 3; c.gridx = 1;
        card.add(showPasswordCheck, c);

        loginButton = new ModernButton("Sign In", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.SHIELD, 16, Color.WHITE));
        loginButton.setPreferredSize(new Dimension(220, 38));
        loginButton.addActionListener(e -> attemptLogin());
        getRootPane().setDefaultButton(loginButton);
        c.gridy = 4; c.gridx = 0; c.gridwidth = 2;
        card.add(loginButton, c);

        messageLabel = new JLabel(" ", SwingConstants.CENTER);
        messageLabel.setFont(DesignTokens.FONT_CAPTION_BOLD);
        messageLabel.setForeground(DesignTokens.DANGER);
        c.gridy = 5;
        card.add(messageLabel, c);

        JTextArea demoInfo = new JTextArea(
                "DEMONSTRATION ACCOUNTS (Fictional Seed Data):\n"
                + "Super Admin : superadmin / super123\n"
                + "Admin       : admin / admin123\n"
                + "Reception   : reception1 / recep123\n"
                + "Doctor      : dr.anita / doctor123\n"
                + "Patient     : patient1 / patient123");
        demoInfo.setEditable(false);
        demoInfo.setFont(DesignTokens.FONT_MONO);
        demoInfo.setForeground(DesignTokens.textSecondary());
        demoInfo.setOpaque(false);
        c.gridy = 6;
        card.add(demoInfo, c);

        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        center.add(card);

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void attemptLogin() {
        String user = usernameField.getText();
        String pass = new String(passwordField.getPassword());
        loginButton.setEnabled(false);

        new SwingWorker<AuthService.AuthResult, Void>() {
            @Override
            protected AuthService.AuthResult doInBackground() {
                return authService.login(user, pass);
            }

            @Override
            protected void done() {
                try {
                    AuthService.AuthResult res = get();
                    if (res.isSuccess()) {
                        if (lockoutTimer != null) lockoutTimer.stop();
                        dispose();
                        new MainFrame().setVisible(true);
                    } else {
                        passwordField.setText("");
                        messageLabel.setText(res.getMessage());
                        if (res.getLockoutSecondsRemaining() > 0) {
                            startLockoutCountdown((int) res.getLockoutSecondsRemaining());
                        } else {
                            loginButton.setEnabled(true);
                        }
                    }
                } catch (Exception ex) {
                    loginButton.setEnabled(true);
                    messageLabel.setText("Login error: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void startLockoutCountdown(int seconds) {
        lockoutSeconds = seconds;
        usernameField.setEnabled(false);
        passwordField.setEnabled(false);
        loginButton.setEnabled(false);
        if (lockoutTimer != null) lockoutTimer.stop();
        lockoutTimer = new Timer(1000, e -> {
            lockoutSeconds--;
            if (lockoutSeconds <= 0) {
                lockoutTimer.stop();
                usernameField.setEnabled(true);
                passwordField.setEnabled(true);
                loginButton.setEnabled(true);
                messageLabel.setText("You may try logging in again.");
            } else {
                messageLabel.setText("Too many failed attempts. Try again in " + lockoutSeconds + "s.");
            }
        });
        lockoutTimer.start();
    }
}
