package hospital;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class LoginForm extends JFrame {

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JCheckBox showPasswordCheck;
    private JButton loginButton;
    private JLabel messageLabel;

    private final Color navy = new Color(25, 45, 80);
    private final Color blue = new Color(45, 105, 180);
    private final Color background = new Color(242, 246, 252);

    // Demo credentials for this project
    private static final String USERNAME = "admin";
    private static final String PASSWORD = "admin123";
    private static final int MAX_ATTEMPTS = 5;
    private static final int LOCKOUT_SECONDS = 30;

    private int failedAttempts = 0;
    private int lockoutRemaining = 0;
    private Timer lockoutTimer;

    public LoginForm() {
        setTitle("Hospital Appointment Management System - Login");
        setSize(500, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(background);

        // Header
        JPanel header = new JPanel(new GridLayout(3, 1));
        header.setBackground(navy);
        header.setBorder(new EmptyBorder(25, 10, 25, 10));
        JLabel title = new JLabel("HAMS", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("HOSPITAL PORTAL", SwingConstants.CENTER);
        sub.setFont(new Font("SansSerif", Font.BOLD, 20));
        sub.setForeground(Color.WHITE);
        JLabel tag = new JLabel("Hospital Appointment Management System", SwingConstants.CENTER);
        tag.setForeground(new Color(200, 215, 235));
        header.add(title);
        header.add(sub);
        header.add(tag);

        // Login card
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 222, 235)),
                new EmptyBorder(25, 30, 25, 30)));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 5, 8, 5);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel welcome = new JLabel("Welcome Back!");
        welcome.setFont(new Font("SansSerif", Font.BOLD, 22));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        card.add(welcome, c);

        JLabel signIn = new JLabel("Sign in to continue");
        signIn.setForeground(Color.GRAY);
        c.gridy = 1;
        card.add(signIn, c);

        usernameField = new JTextField(14);
        passwordField = new JPasswordField(14);
        final char defaultEchoChar = passwordField.getEchoChar();

        c.gridwidth = 1;
        c.gridy = 2; c.gridx = 0; card.add(new JLabel("Username"), c);
        c.gridx = 1; card.add(usernameField, c);
        c.gridy = 3; c.gridx = 0; card.add(new JLabel("Password"), c);
        c.gridx = 1; card.add(passwordField, c);

        showPasswordCheck = new JCheckBox("Show password");
        showPasswordCheck.setBackground(Color.WHITE);
        showPasswordCheck.setFocusPainted(false);
        showPasswordCheck.addActionListener(e ->
                passwordField.setEchoChar(showPasswordCheck.isSelected() ? (char) 0 : defaultEchoChar));
        c.gridy = 4; c.gridx = 1;
        card.add(showPasswordCheck, c);

        loginButton = new JButton("LOGIN");
        loginButton.setBackground(blue);
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);
        loginButton.setFont(new Font("SansSerif", Font.BOLD, 14));
        loginButton.addActionListener(e -> login());
        getRootPane().setDefaultButton(loginButton);
        c.gridy = 5; c.gridx = 0; c.gridwidth = 2;
        card.add(loginButton, c);

        messageLabel = new JLabel(" ", SwingConstants.CENTER);
        messageLabel.setForeground(Color.RED);
        c.gridy = 6;
        card.add(messageLabel, c);

        JLabel note = new JLabel("Authorized access only", SwingConstants.CENTER);
        note.setFont(new Font("SansSerif", Font.ITALIC, 12));
        note.setForeground(Color.GRAY);
        c.gridy = 7;
        card.add(note, c);

        JPanel center = new JPanel(new GridBagLayout());
        center.setBackground(background);
        center.add(card);

        mainPanel.add(header, BorderLayout.NORTH);
        mainPanel.add(center, BorderLayout.CENTER);
        setContentPane(mainPanel);
    }

    private void login() {
        if (lockoutRemaining > 0) return;

        String user = usernameField.getText().trim();
        String pass = new String(passwordField.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            messageLabel.setText("Please enter username and password.");
        } else if (user.equals(USERNAME) && pass.equals(PASSWORD)) {
            if (lockoutTimer != null) lockoutTimer.stop();
            dispose();
            new AdminDashboard().setVisible(true);
        } else {
            failedAttempts++;
            passwordField.setText("");
            if (failedAttempts >= MAX_ATTEMPTS) {
                startLockout();
            } else {
                int left = MAX_ATTEMPTS - failedAttempts;
                messageLabel.setText("Invalid credentials. " + left + " attempt" + (left == 1 ? "" : "s") + " left.");
            }
        }
    }

    private void startLockout() {
        lockoutRemaining = LOCKOUT_SECONDS;
        loginButton.setEnabled(false);
        usernameField.setEnabled(false);
        passwordField.setEnabled(false);
        messageLabel.setText("Too many failed attempts. Try again in " + lockoutRemaining + "s.");

        lockoutTimer = new Timer(1000, e -> {
            lockoutRemaining--;
            if (lockoutRemaining <= 0) {
                lockoutTimer.stop();
                failedAttempts = 0;
                loginButton.setEnabled(true);
                usernameField.setEnabled(true);
                passwordField.setEnabled(true);
                messageLabel.setText(" ");
                usernameField.requestFocus();
            } else {
                messageLabel.setText("Too many failed attempts. Try again in " + lockoutRemaining + "s.");
            }
        });
        lockoutTimer.start();
    }
}
