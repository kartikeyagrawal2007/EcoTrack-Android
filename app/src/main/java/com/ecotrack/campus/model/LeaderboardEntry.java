package com.ecotrack.campus.model;

public class LeaderboardEntry {

    private final String name;
    private final String department;
    private final int points;
    private final boolean currentUser;
    private int rank;

    public LeaderboardEntry(String name, String department, int points, boolean currentUser) {
        this.name = name;
        this.department = department;
        this.points = points;
        this.currentUser = currentUser;
    }

    public String getName() { return name; }
    public String getDepartment() { return department; }
    public int getPoints() { return points; }
    public boolean isCurrentUser() { return currentUser; }
    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }
}
