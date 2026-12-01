package com.ecotrack.campus.model;

public class User {

    private final long id;
    private final String name;
    private final String phone;
    private final String department;

    public User(long id, String name, String phone, String department) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.department = department;
    }

    public long getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getDepartment() { return department; }

    /** First name only, used for the home screen greeting. */
    public String getFirstName() {
        String trimmed = name.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }
}
