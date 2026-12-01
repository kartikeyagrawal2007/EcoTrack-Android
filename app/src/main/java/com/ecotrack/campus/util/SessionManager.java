package com.ecotrack.campus.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps the logged-in user's id in SharedPreferences so the session survives app restarts. */
public class SessionManager {

    private static final String PREFS = "ecotrack_session";
    private static final String KEY_USER_ID = "user_id";
    private static final long NO_USER = -1L;

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void login(long userId) {
        prefs.edit().putLong(KEY_USER_ID, userId).apply();
    }

    public void logout() {
        prefs.edit().remove(KEY_USER_ID).apply();
    }

    public boolean isLoggedIn() {
        return getUserId() != NO_USER;
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, NO_USER);
    }
}
