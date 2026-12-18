package com.ecotrack.campus.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps the logged-in user's Firebase uid and local SQLite id in SharedPreferences. */
public class SessionManager {

    private static final String PREFS = "ecotrack_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FIREBASE_UID = "firebase_uid";
    private static final long NO_USER = -1L;

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void login(String firebaseUid, long userId) {
        prefs.edit()
                .putString(KEY_FIREBASE_UID, firebaseUid)
                .putLong(KEY_USER_ID, userId)
                .apply();
    }

    public void logout() {
        prefs.edit().clear().apply();
    }

    public boolean isLoggedIn() {
        return getFirebaseUid() != null && getUserId() != NO_USER;
    }

    public String getFirebaseUid() {
        return prefs.getString(KEY_FIREBASE_UID, null);
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, NO_USER);
    }
}
