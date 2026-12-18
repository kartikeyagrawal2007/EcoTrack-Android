package com.ecotrack.campus.model;

public class CampusEvent {

    private final String id;
    private final String title;
    private final String description;
    private final long startsAtMillis;
    private final String location;
    private final int attendees;
    private final boolean going;

    public CampusEvent(String id, String title, String description, long startsAtMillis,
                       String location, int attendees, boolean going) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.startsAtMillis = startsAtMillis;
        this.location = location;
        this.attendees = attendees;
        this.going = going;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public long getStartsAtMillis() { return startsAtMillis; }
    public String getLocation() { return location; }
    /** Total attendees, including the current user when they have RSVP'd. */
    public int getAttendees() { return attendees; }
    public boolean isGoing() { return going; }
}
