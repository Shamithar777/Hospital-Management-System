package hospital.service;

import hospital.dao.AuditLogDao;
import hospital.dao.UserDao;
import hospital.db.DatabaseManager;
import hospital.model.User;
import hospital.security.PasswordHasher;
import hospital.security.SessionManager;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Handles secure authentication, BCrypt verification, 5-attempt 30-second lockout,
 * password changes, and audit/login history logging.
 */
public class AuthService {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int LOCKOUT_SECONDS = 30;

    private final UserDao userDao;
    private final AuditLogDao auditDao;

    public AuthService() {
        this(DatabaseManager.getInstance());
    }

    public AuthService(DatabaseManager db) {
        this.userDao = new UserDao(db);
        this.auditDao = new AuditLogDao(db);
    }

    public static class AuthResult {
        private final boolean success;
        private final User user;
        private final String message;
        private final long lockoutSecondsRemaining;

        public AuthResult(boolean success, User user, String message, long lockoutSecondsRemaining) {
            this.success = success;
            this.user = user;
            this.message = message;
            this.lockoutSecondsRemaining = lockoutSecondsRemaining;
        }

        public boolean isSuccess() { return success; }
        public User getUser() { return user; }
        public String getMessage() { return message; }
        public long getLockoutSecondsRemaining() { return lockoutSecondsRemaining; }
    }

    public AuthResult login(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            return new AuthResult(false, null, "Please enter username and password.", 0);
        }
        String uname = username.trim();
        User user = userDao.findByUsername(uname);
        if (user == null) {
            userDao.recordLoginHistory(null, uname, false, "Unknown username");
            auditDao.log(null, uname, "LOGIN_FAILED", "USER", uname, "Failed login: unknown username");
            return new AuthResult(false, null, "Invalid username or password.", 0);
        }

        if (!user.isActive()) {
            userDao.recordLoginHistory(user.getUserId(), uname, false, "Account deactivated");
            return new AuthResult(false, null, "This account is deactivated. Contact an administrator.", 0);
        }

        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            long secs = Math.max(1, Duration.between(now, user.getLockedUntil()).getSeconds());
            userDao.recordLoginHistory(user.getUserId(), uname, false, "Account locked");
            return new AuthResult(false, null,
                    "Too many failed attempts. Try again in " + secs + "s.", secs);
        }

        if (PasswordHasher.verify(password, user.getPasswordHash())) {
            userDao.updateLastLogin(user.getUserId());
            userDao.recordLoginHistory(user.getUserId(), uname, true, "Login successful");
            auditDao.log(user.getUserId(), uname, "LOGIN", "USER", String.valueOf(user.getUserId()),
                    "Logged in as " + user.getRole().getDisplayName());
            SessionManager.setCurrentUser(user);
            return new AuthResult(true, user, "Welcome, " + user.getFullName(), 0);
        }

        int attempts = user.getFailedAttempts() + 1;
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LocalDateTime until = now.plusSeconds(LOCKOUT_SECONDS);
            userDao.updateLockState(user.getUserId(), 0, until);
            userDao.recordLoginHistory(user.getUserId(), uname, false, "Locked for 30s after 5 failures");
            auditDao.log(user.getUserId(), uname, "ACCOUNT_LOCKED", "USER", String.valueOf(user.getUserId()),
                    "Locked for 30 seconds after 5 failed attempts");
            return new AuthResult(false, null,
                    "Too many failed attempts. Locked for " + LOCKOUT_SECONDS + "s.", LOCKOUT_SECONDS);
        } else {
            userDao.updateLockState(user.getUserId(), attempts, null);
            int remaining = MAX_FAILED_ATTEMPTS - attempts;
            userDao.recordLoginHistory(user.getUserId(), uname, false, "Invalid password");
            auditDao.log(user.getUserId(), uname, "LOGIN_FAILED", "USER", String.valueOf(user.getUserId()),
                    "Failed login attempt (" + attempts + "/" + MAX_FAILED_ATTEMPTS + ")");
            return new AuthResult(false, null,
                    "Invalid credentials. " + remaining + " attempt" + (remaining == 1 ? "" : "s") + " left.", 0);
        }
    }

    public boolean changePassword(int userId, String currentPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters.");
        }
        User user = SessionManager.getCurrentUser();
        if (user == null || user.getUserId() != userId) {
            throw new IllegalStateException("Unauthorized password change request.");
        }
        if (!PasswordHasher.verify(currentPassword, user.getPasswordHash())) {
            return false;
        }
        String newHash = PasswordHasher.hash(newPassword);
        userDao.updatePassword(userId, newHash);
        user.setPasswordHash(newHash);
        auditDao.log(userId, user.getUsername(), "PASSWORD_CHANGED", "USER",
                String.valueOf(userId), "User changed account password");
        return true;
    }

    public void logout() {
        User u = SessionManager.getCurrentUser();
        if (u != null) {
            auditDao.log(u.getUserId(), u.getUsername(), "LOGOUT", "USER",
                    String.valueOf(u.getUserId()), "User logged out");
        }
        SessionManager.logout();
    }
}
