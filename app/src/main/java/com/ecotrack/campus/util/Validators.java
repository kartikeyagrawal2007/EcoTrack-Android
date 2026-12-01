package com.ecotrack.campus.util;

/** Input validation for the sign-up and login forms. Pure Java so it can be unit tested. */
public final class Validators {

    private Validators() { }

    /** Indian mobile numbers are 10 digits and start with 6, 7, 8 or 9. */
    public static boolean isValidIndianMobile(String phone) {
        return phone != null && phone.matches("[6-9]\\d{9}");
    }

    /** At least two letters; letters, spaces, dots and apostrophes only. */
    public static boolean isValidName(String name) {
        if (name == null) return false;
        String trimmed = name.trim();
        return trimmed.length() >= 2 && trimmed.length() <= 40 && trimmed.matches("[\\p{L} .']+");
    }

    public static boolean isValidOtp(String otp) {
        return otp != null && otp.matches("\\d{4}");
    }
}
