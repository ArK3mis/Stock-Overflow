package src.util;

import java.util.prefs.Preferences;

/**
 * Small per-computer preferences (they are not shared through the database).
 * Colours and sizes live in {@link src.ui.Theme}; this holds everything else.
 */
public final class AppPrefs {

    private static final Preferences PREFS = Preferences.userNodeForPackage(AppPrefs.class);

    private static final String START_PAGE = "startPage";
    private static final String CONFIRM_LOGOUT = "confirmLogout";

    private AppPrefs() {
    }

    /** Page opened right after signing in. */
    public static String startPage() {
        return PREFS.get(START_PAGE, "dashboard");
    }

    public static void setStartPage(String pageId) {
        put(START_PAGE, pageId);
    }

    /** Ask "Sign out?" before leaving. */
    public static boolean confirmLogout() {
        return PREFS.getBoolean(CONFIRM_LOGOUT, true);
    }

    public static void setConfirmLogout(boolean value) {
        try {
            PREFS.putBoolean(CONFIRM_LOGOUT, value);
            PREFS.flush();
        } catch (Exception e) {
            // not saved; the app keeps working
        }
    }

    public static void reset() {
        setStartPage("dashboard");
        setConfirmLogout(true);
    }

    private static void put(String key, String value) {
        try {
            PREFS.put(key, value);
            PREFS.flush();
        } catch (Exception e) {
            // not saved; the app keeps working
        }
    }
}
