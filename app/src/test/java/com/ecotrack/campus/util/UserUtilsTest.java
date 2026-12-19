package com.ecotrack.campus.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecotrack.campus.model.User;

import org.junit.Test;

public class UserUtilsTest {

    @Test
    public void matchesOnlyOnExactFirebaseUidNotPhone() {
        User otherUser = new User(1L, "uid-donn", "donn", "9876543210", "CSE, 3rd year");
        User legacyUser = new User(2L, null, "legacy", "9876543210", "IT, 2nd year");
        User currentUser = new User(3L, "uid-john", "johnthedon", "9876543210", "ECE, 4th year");

        assertFalse(UserUtils.matchesFirebaseUid(otherUser, "uid-john"));
        assertFalse(UserUtils.matchesFirebaseUid(legacyUser, "uid-john"));
        assertFalse(UserUtils.matchesFirebaseUid(currentUser, ""));
        assertFalse(UserUtils.matchesFirebaseUid(currentUser, null));
        assertTrue(UserUtils.matchesFirebaseUid(currentUser, "uid-john"));
    }

    @Test
    public void fromFirestoreIgnoresMismatchedLocalUserWithSamePhone() {
        User staleLocal = new User(1L, "uid-donn", "donn", "9876543210", "CSE, 1st year");

        User resolved = UserUtils.fromFirestore(
                "uid-john", "johnthedon", "9876543210", "ECE", "3rd year", 400, staleLocal);

        assertNotNull(resolved);
        assertEquals(-1L, resolved.getId());
        assertEquals("uid-john", resolved.getFirebaseUid());
        assertEquals("johnthedon", resolved.getName());
        assertEquals("ECE, 3rd year", resolved.getDepartment());
        assertEquals(400, resolved.getPoints());
    }

    @Test
    public void fromFirestorePreservesLocalIdOnlyWhenFirebaseUidMatches() {
        User matchingLocal = new User(7L, "uid-john", "old name", "9876543210", "CSE, 2nd year");

        User resolved = UserUtils.fromFirestore(
                "uid-john", "johnthedon", "9876543210", "CSE", "3rd year", 400, matchingLocal);

        assertNotNull(resolved);
        assertEquals(7L, resolved.getId());
        assertEquals("johnthedon", resolved.getName());
        assertEquals("CSE, 3rd year", resolved.getDepartment());
        assertEquals(400, resolved.getPoints());

        assertNull(UserUtils.fromFirestore(
                "uid-new", null, "9876543210", "CSE", "1st year", 0, matchingLocal));
    }

    @Test
    public void formatsAndSplitsDepartmentAndYear() {
        assertEquals("CSE, 3rd year", UserUtils.formatDepartment("CSE", "3rd year"));
        assertEquals("CSE", UserUtils.formatDepartment("CSE", ""));
        assertArrayEquals(new String[]{"CSE", "3rd year"},
                UserUtils.splitDepartment("CSE, 3rd year"));
        assertArrayEquals(new String[]{"CSE", ""}, UserUtils.splitDepartment("CSE"));
    }
}
