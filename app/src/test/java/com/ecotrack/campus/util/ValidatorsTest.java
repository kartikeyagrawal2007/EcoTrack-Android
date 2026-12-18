package com.ecotrack.campus.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ValidatorsTest {

    @Test
    public void acceptsValidIndianMobileNumbers() {
        assertTrue(Validators.isValidIndianMobile("9876543210"));
        assertTrue(Validators.isValidIndianMobile("6000000000"));
    }

    @Test
    public void rejectsInvalidMobileNumbers() {
        assertFalse(Validators.isValidIndianMobile(null));
        assertFalse(Validators.isValidIndianMobile(""));
        assertFalse(Validators.isValidIndianMobile("987654321"));   // 9 digits
        assertFalse(Validators.isValidIndianMobile("98765432100")); // 11 digits
        assertFalse(Validators.isValidIndianMobile("5876543210"));  // starts with 5
        assertFalse(Validators.isValidIndianMobile("98765abcde"));
    }

    @Test
    public void validatesNames() {
        assertTrue(Validators.isValidName("Kartikey Agrawal"));
        assertTrue(Validators.isValidName("D'Souza"));
        assertFalse(Validators.isValidName("A"));
        assertFalse(Validators.isValidName("   "));
        assertFalse(Validators.isValidName("R2D2"));
        assertFalse(Validators.isValidName(null));
    }

    @Test
    public void validatesOtp() {
        assertTrue(Validators.isValidOtp("123456"));
        assertFalse(Validators.isValidOtp("1234"));
        assertFalse(Validators.isValidOtp("12345"));
        assertFalse(Validators.isValidOtp("1234567"));
        assertFalse(Validators.isValidOtp("1234a6"));
        assertFalse(Validators.isValidOtp(null));
    }
}
