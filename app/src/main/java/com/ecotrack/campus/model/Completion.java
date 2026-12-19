package com.ecotrack.campus.model;

/** One completed challenge in the user's history. */
public class Completion {

    private final long id;
    private final String challengeId;
    private final String challengeTitle;
    private final String category;
    private final String completedOn; // yyyy-MM-dd
    private final String proofPath;
    private final int points;
    /** pending, approved or rejected; older completions count as approved. */
    private String status = "approved";

    public Completion(long id, String challengeTitle, String category, String completedOn,
                      String proofPath, int points) {
        this(id, "", challengeTitle, category, completedOn, proofPath, points);
    }

    public Completion(long id, String challengeId, String challengeTitle, String category,
                      String completedOn, String proofPath, int points) {
        this.id = id;
        this.challengeId = challengeId;
        this.challengeTitle = challengeTitle;
        this.category = category;
        this.completedOn = completedOn;
        this.proofPath = proofPath;
        this.points = points;
    }

    public long getId() { return id; }
    public String getChallengeId() { return challengeId; }
    public String getChallengeTitle() { return challengeTitle; }
    public String getCategory() { return category; }
    public String getCompletedOn() { return completedOn; }
    public String getProofPath() { return proofPath; }
    public int getPoints() { return points; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
