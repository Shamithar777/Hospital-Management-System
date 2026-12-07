package hospital.security;

import hospital.model.User;
import hospital.model.enums.RoleType;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Manages the active authenticated user session and role-based access control (RBAC).
 */
public final class SessionManager {
    private static volatile User currentUser;

    private SessionManager() {}

    public static void setCurrentUser(User user) {
        currentUser = user;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static Integer getCurrentUserId() {
        return currentUser != null ? currentUser.getUserId() : null;
    }

    public static String getCurrentUsername() {
        return currentUser != null ? currentUser.getUsername() : "SYSTEM";
    }

    public static RoleType getCurrentRole() {
        return currentUser != null ? currentUser.getRole() : null;
    }

    public static boolean isAuthenticated() {
        return currentUser != null;
    }

    public static boolean hasRole(RoleType... allowedRoles) {
        if (currentUser == null || currentUser.getRole() == null) return false;
        Set<RoleType> set = EnumSet.noneOf(RoleType.class);
        set.addAll(Arrays.asList(allowedRoles));
        return set.contains(currentUser.getRole());
    }

    public static boolean isAdminOrSuper() {
        return hasRole(RoleType.SUPER_ADMIN, RoleType.ADMIN);
    }

    public static void logout() {
        currentUser = null;
    }
}
