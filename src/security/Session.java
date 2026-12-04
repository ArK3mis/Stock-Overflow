package src.security;

import src.model.User;

/** The account that is currently signed in. */
public final class Session {

    private static User current;

    private Session() {
    }

    public static synchronized void start(User user) {
        current = user;
    }

    public static synchronized void end() {
        current = null;
    }

    public static synchronized User user() {
        return current;
    }

    public static synchronized boolean isSignedIn() {
        return current != null;
    }

    public static synchronized boolean can(Permission permission) {
        return current != null && current.getRole().can(permission);
    }

    /** Service classes call this before doing any protected work. */
    public static void require(Permission permission) {
        if (!can(permission)) {
            throw new SecurityException("You do not have permission to do this.");
        }
    }
}
