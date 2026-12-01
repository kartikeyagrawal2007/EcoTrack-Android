package com.ecotrack.campus.model;

/**
 * A daily eco-challenge a student can complete by uploading a photo as proof.
 * Challenges repeat every day, so {@code completedToday} is computed per day.
 */
public class Challenge {

    public static final String CATEGORY_GREEN = "Green";
    public static final String CATEGORY_HEALTH = "Health";
    public static final String CATEGORY_COMMUNITY = "Community";

    private final String id;
    private final String title;
    private final String description;
    private final String category;
    private final int points;
    private boolean completedToday;

    public Challenge(String id, String title, String description, String category, int points) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.points = points;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public int getPoints() { return points; }
    public boolean isCompletedToday() { return completedToday; }
    public void setCompletedToday(boolean completedToday) { this.completedToday = completedToday; }
}
