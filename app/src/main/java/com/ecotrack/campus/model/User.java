package com.ecotrack.campus.model;

public class User {

    private final long id;
    private final String firebaseUid;
    private final String name;
    private final String phone;
    private final String department;
    private final int points;

    public User(long id, String name, String phone, String department) {
        this(id, null, name, phone, department, 0);
    }

    public User(long id, String firebaseUid, String name, String phone, String department) {
        this(id, firebaseUid, name, phone, department, 0);
    }

    public User(long id, String firebaseUid, String name, String phone, String department, int points) {
        this.id = id;
        this.firebaseUid = firebaseUid;
        this.name = name;
        this.phone = phone;
        this.department = department;
        this.points = points;
    }

    public long getId() { return id; }
    public String getFirebaseUid() { return firebaseUid; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getDepartment() { return department; }
    public int getPoints() { return points; }

    /** First name only, used for the home screen greeting. */
    public String getFirstName() {
        String trimmed = name.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }
}
