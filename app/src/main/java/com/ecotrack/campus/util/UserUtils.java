package com.ecotrack.campus.util;

import com.ecotrack.campus.model.User;

/** Pure-Java helpers for matching users strictly by Firebase uid and formatting profile fields. */
public final class UserUtils {

    private UserUtils() { }

    /**
     * Returns {@code true} only when {@code user} belongs to {@code firebaseUid}.
     * Phone numbers are never used as a substitute identity match.
     */
    public static boolean matchesFirebaseUid(User user, String firebaseUid) {
        if (user == null || firebaseUid == null || firebaseUid.trim().isEmpty()) {
            return false;
        }
        return firebaseUid.equals(user.getFirebaseUid());
    }

    public static String formatDepartment(String department, String year) {
        String d = department != null ? department.trim() : "";
        String y = year != null ? year.trim() : "";
        if (!d.isEmpty() && !y.isEmpty()) return d + ", " + y;
        return !d.isEmpty() ? d : y;
    }

    public static String[] splitDepartment(String fullDepartment) {
        if (fullDepartment == null) return new String[]{"", ""};
        int comma = fullDepartment.indexOf(',');
        if (comma < 0) return new String[]{fullDepartment.trim(), ""};
        return new String[]{
                fullDepartment.substring(0, comma).trim(),
                fullDepartment.substring(comma + 1).trim()
        };
    }

    /**
     * Builds the authoritative {@link User} from Firestore fields, using {@code localFallback}
     * only if its {@code firebaseUid} matches {@code firebaseUid}.
     */
    public static User fromFirestore(String firebaseUid, String name, String phone,
                                     String department, String year, int points,
                                     User localFallback) {
        User safeFallback = matchesFirebaseUid(localFallback, firebaseUid) ? localFallback : null;
        String resolvedName = nonBlankOr(name, safeFallback != null ? safeFallback.getName() : "");
        String resolvedPhone = nonBlankOr(phone, safeFallback != null ? safeFallback.getPhone() : "");
        String formattedDept = formatDepartment(department, year);
        String resolvedDept = !formattedDept.isEmpty()
                ? formattedDept
                : (safeFallback != null ? safeFallback.getDepartment() : "");
        long localId = safeFallback != null ? safeFallback.getId() : -1L;
        if (resolvedName.isEmpty()) return null;
        return new User(localId, firebaseUid, resolvedName, resolvedPhone, resolvedDept, points);
    }

    private static String nonBlankOr(String primary, String fallback) {
        if (primary != null && !primary.trim().isEmpty()) return primary.trim();
        return fallback != null ? fallback.trim() : "";
    }
}
