package com.ecotrack.campus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.ecotrack.campus.model.CampusEvent;
import com.ecotrack.campus.model.Challenge;
import com.ecotrack.campus.model.Completion;
import com.ecotrack.campus.model.LeaderboardEntry;
import com.ecotrack.campus.model.User;
import com.ecotrack.campus.util.StreakCalculator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Single entry point the UI uses to read and write app data. */
public class EcoRepository {

    private final EcoDbHelper dbHelper;

    public EcoRepository(Context context) {
        dbHelper = EcoDbHelper.getInstance(context);
    }

    private static String today() {
        return LocalDate.now().toString();
    }

    // ---------- Users ----------

    public User findUserByPhone(String phone) {
        try (Cursor c = dbHelper.getReadableDatabase().query(EcoDbHelper.T_USERS, null,
                "phone = ?", new String[]{phone}, null, null, null)) {
            return c.moveToFirst() ? readUser(c) : null;
        }
    }

    public User getUser(long id) {
        try (Cursor c = dbHelper.getReadableDatabase().query(EcoDbHelper.T_USERS, null,
                "id = ?", new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? readUser(c) : null;
        }
    }

    public long createUser(String name, String phone, String department) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("phone", phone);
        v.put("department", department);
        v.put("created_at", System.currentTimeMillis());
        return dbHelper.getWritableDatabase().insertOrThrow(EcoDbHelper.T_USERS, null, v);
    }

    private User readUser(Cursor c) {
        return new User(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("phone")),
                c.getString(c.getColumnIndexOrThrow("department")));
    }

    // ---------- Challenges ----------

    /** All challenges, each marked with whether this user already completed it today. */
    public List<Challenge> getChallenges(long userId) {
        List<Challenge> list = new ArrayList<>();
        String sql = "SELECT ch.*, EXISTS(SELECT 1 FROM " + EcoDbHelper.T_COMPLETIONS + " co"
                + " WHERE co.challenge_id = ch.id AND co.user_id = ? AND co.completed_on = ?) AS done"
                + " FROM " + EcoDbHelper.T_CHALLENGES + " ch ORDER BY ch.id";
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(userId), today()})) {
            while (c.moveToNext()) {
                Challenge ch = new Challenge(
                        c.getString(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("description")),
                        c.getString(c.getColumnIndexOrThrow("category")),
                        c.getInt(c.getColumnIndexOrThrow("points")));
                ch.setCompletedToday(c.getInt(c.getColumnIndexOrThrow("done")) == 1);
                list.add(ch);
            }
        }
        return list;
    }

    public Challenge getChallenge(long userId, String challengeId) {
        for (Challenge ch : getChallenges(userId)) {
            if (ch.getId().equals(challengeId)) return ch;
        }
        return null;
    }

    /** The highlighted challenge rotates daily so everyone on campus sees the same one. */
    public static int featuredIndex(int challengeCount) {
        if (challengeCount == 0) return -1;
        return LocalDate.now().getDayOfYear() % challengeCount;
    }

    /** Records a completion. Returns false if this challenge was already completed today. */
    public boolean completeChallenge(long userId, Challenge challenge, String proofPath) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("challenge_id", challenge.getId());
        v.put("completed_on", today());
        v.put("proof_path", proofPath);
        v.put("points", challenge.getPoints());
        long row = dbHelper.getWritableDatabase().insertWithOnConflict(
                EcoDbHelper.T_COMPLETIONS, null, v, SQLiteDatabase.CONFLICT_IGNORE);
        return row != -1;
    }

    // ---------- Stats ----------

    public int getTotalPoints(long userId) {
        return queryInt("SELECT COALESCE(SUM(points), 0) FROM " + EcoDbHelper.T_COMPLETIONS
                + " WHERE user_id = ?", userId);
    }

    public int getCompletedCount(long userId) {
        return queryInt("SELECT COUNT(*) FROM " + EcoDbHelper.T_COMPLETIONS
                + " WHERE user_id = ?", userId);
    }

    public int getCurrentStreak(long userId) {
        List<LocalDate> days = new ArrayList<>();
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(
                "SELECT DISTINCT completed_on FROM " + EcoDbHelper.T_COMPLETIONS + " WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                days.add(LocalDate.parse(c.getString(0)));
            }
        }
        return StreakCalculator.currentStreak(days, LocalDate.now());
    }

    private int queryInt(String sql, long userId) {
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public List<Completion> getHistory(long userId) {
        List<Completion> list = new ArrayList<>();
        String sql = "SELECT co.id, ch.title, ch.category, co.completed_on, co.proof_path, co.points"
                + " FROM " + EcoDbHelper.T_COMPLETIONS + " co"
                + " JOIN " + EcoDbHelper.T_CHALLENGES + " ch ON ch.id = co.challenge_id"
                + " WHERE co.user_id = ? ORDER BY co.completed_on DESC, co.id DESC";
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(new Completion(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getInt(5)));
            }
        }
        return list;
    }

    // ---------- Leaderboard ----------

    public List<LeaderboardEntry> getLeaderboard(long userId) {
        List<LeaderboardEntry> list = new ArrayList<>();
        try (Cursor c = dbHelper.getReadableDatabase().query(EcoDbHelper.T_PEERS, null,
                null, null, null, null, null)) {
            while (c.moveToNext()) {
                list.add(new LeaderboardEntry(
                        c.getString(c.getColumnIndexOrThrow("name")),
                        c.getString(c.getColumnIndexOrThrow("department")),
                        c.getInt(c.getColumnIndexOrThrow("points")),
                        false));
            }
        }
        User me = getUser(userId);
        if (me != null) {
            list.add(new LeaderboardEntry(me.getName(), me.getDepartment(),
                    getTotalPoints(userId), true));
        }
        // Highest points first; on a tie the current user ranks below the earlier scorer.
        list.sort((a, b) -> {
            if (a.getPoints() != b.getPoints()) return Integer.compare(b.getPoints(), a.getPoints());
            return Boolean.compare(a.isCurrentUser(), b.isCurrentUser());
        });
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setRank(i + 1);
        }
        return list;
    }

    // ---------- Events ----------

    public List<CampusEvent> getUpcomingEvents(long userId) {
        List<CampusEvent> list = new ArrayList<>();
        String sql = "SELECT e.*, EXISTS(SELECT 1 FROM " + EcoDbHelper.T_RSVPS + " r"
                + " WHERE r.event_id = e.id AND r.user_id = ?) AS going"
                + " FROM " + EcoDbHelper.T_EVENTS + " e WHERE e.starts_at >= ? ORDER BY e.starts_at";
        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(userId), String.valueOf(System.currentTimeMillis())})) {
            while (c.moveToNext()) {
                boolean going = c.getInt(c.getColumnIndexOrThrow("going")) == 1;
                int base = c.getInt(c.getColumnIndexOrThrow("base_attendees"));
                list.add(new CampusEvent(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("description")),
                        c.getLong(c.getColumnIndexOrThrow("starts_at")),
                        c.getString(c.getColumnIndexOrThrow("location")),
                        going ? base + 1 : base,
                        going));
            }
        }
        return list;
    }

    /** Toggles the user's RSVP. Returns true if the user is now going. */
    public boolean toggleRsvp(long userId, long eventId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        int removed = db.delete(EcoDbHelper.T_RSVPS, "user_id = ? AND event_id = ?",
                new String[]{String.valueOf(userId), String.valueOf(eventId)});
        if (removed > 0) return false;
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("event_id", eventId);
        db.insert(EcoDbHelper.T_RSVPS, null, v);
        return true;
    }
}
