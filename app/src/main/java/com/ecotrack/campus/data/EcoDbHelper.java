package com.ecotrack.campus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.ecotrack.campus.model.Challenge;

import java.util.Arrays;
import java.util.List;

/**
 * Local SQLite database. Keeps the local users mirror (and legacy offline tables).
 */
public class EcoDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "ecotrack.db";
    private static final int DB_VERSION = 4;

    public static final String T_USERS = "users";
    public static final String T_CHALLENGES = "challenges";
    public static final String T_COMPLETIONS = "completions";

    private static EcoDbHelper instance;

    public static synchronized EcoDbHelper getInstance(Context context) {
        if (instance == null) {
            instance = new EcoDbHelper(context.getApplicationContext());
        }
        return instance;
    }

    private EcoDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_USERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "firebase_uid TEXT UNIQUE,"
                + "name TEXT NOT NULL,"
                + "phone TEXT NOT NULL,"
                + "department TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + T_CHALLENGES + " ("
                + "id TEXT PRIMARY KEY,"
                + "title TEXT NOT NULL,"
                + "description TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "points INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + T_COMPLETIONS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL REFERENCES " + T_USERS + "(id) ON DELETE CASCADE,"
                + "challenge_id TEXT NOT NULL REFERENCES " + T_CHALLENGES + "(id),"
                + "completed_on TEXT NOT NULL,"
                + "proof_path TEXT,"
                + "points INTEGER NOT NULL,"
                + "UNIQUE(user_id, challenge_id, completed_on))");

        seedChallenges(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + T_USERS + " ADD COLUMN firebase_uid TEXT");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_firebase_uid ON "
                    + T_USERS + "(firebase_uid)");
        }
        if (oldVersion < 3) {
            db.execSQL("DROP TABLE IF EXISTS leaderboard_peers");
        }
        if (oldVersion < 4) {
            db.execSQL("DROP TABLE IF EXISTS rsvps");
            db.execSQL("DROP TABLE IF EXISTS events");
        }
    }

    /** Canonical list of the 8 default campus challenges, shared between SQLite and Firestore seeding. */
    public static List<Challenge> defaultChallenges() {
        return Arrays.asList(
                new Challenge("c1", "Use a reusable bottle today",
                        "Carry your own bottle and refill it at the campus water points instead of buying packaged water.",
                        Challenge.CATEGORY_GREEN, 50),
                new Challenge("c2", "Walk or cycle to college",
                        "Skip the auto or bike for your commute today. Take a photo on the way.",
                        Challenge.CATEGORY_HEALTH, 30),
                new Challenge("c3", "Share notes with juniors",
                        "Help a junior with notes or a doubt from a subject you have already cleared.",
                        Challenge.CATEGORY_COMMUNITY, 40),
                new Challenge("c4", "Avoid plastic for a day",
                        "No plastic bags, straws or single-use cups. Carry a cloth bag and your own cup.",
                        Challenge.CATEGORY_GREEN, 50),
                new Challenge("c5", "Take the stairs all day",
                        "No lifts today, even to the fourth floor labs.",
                        Challenge.CATEGORY_HEALTH, 20),
                new Challenge("c6", "Switch off unused lights and fans",
                        "Turn off lights, fans and projectors when you leave a classroom or lab.",
                        Challenge.CATEGORY_GREEN, 25),
                new Challenge("c7", "Segregate your waste",
                        "Use the wet and dry bins correctly in the canteen and hostel.",
                        Challenge.CATEGORY_GREEN, 30),
                new Challenge("c8", "Donate old books or clothes",
                        "Drop off books, stationery or clothes at the NSS collection box.",
                        Challenge.CATEGORY_COMMUNITY, 60)
        );
    }

    private void seedChallenges(SQLiteDatabase db) {
        for (Challenge ch : defaultChallenges()) {
            insertChallenge(db, ch.getId(), ch.getTitle(), ch.getDescription(),
                    ch.getCategory(), ch.getPoints());
        }
    }

    private void insertChallenge(SQLiteDatabase db, String id, String title, String description,
                                 String category, int points) {
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("title", title);
        v.put("description", description);
        v.put("category", category);
        v.put("points", points);
        db.insert(T_CHALLENGES, null, v);
    }
}
