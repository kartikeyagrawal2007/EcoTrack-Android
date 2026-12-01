package com.ecotrack.campus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.Calendar;

/**
 * Local SQLite database. Creates the schema and seeds the challenge catalogue,
 * campus events and other students on the leaderboard.
 */
public class EcoDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "ecotrack.db";
    private static final int DB_VERSION = 1;

    public static final String T_USERS = "users";
    public static final String T_CHALLENGES = "challenges";
    public static final String T_COMPLETIONS = "completions";
    public static final String T_PEERS = "leaderboard_peers";
    public static final String T_EVENTS = "events";
    public static final String T_RSVPS = "rsvps";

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
                + "name TEXT NOT NULL,"
                + "phone TEXT NOT NULL UNIQUE,"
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

        db.execSQL("CREATE TABLE " + T_PEERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL,"
                + "department TEXT NOT NULL,"
                + "points INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + T_EVENTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "description TEXT NOT NULL,"
                + "starts_at INTEGER NOT NULL,"
                + "location TEXT NOT NULL,"
                + "base_attendees INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + T_RSVPS + " ("
                + "user_id INTEGER NOT NULL REFERENCES " + T_USERS + "(id) ON DELETE CASCADE,"
                + "event_id INTEGER NOT NULL REFERENCES " + T_EVENTS + "(id) ON DELETE CASCADE,"
                + "PRIMARY KEY(user_id, event_id))");

        seedChallenges(db);
        seedPeers(db);
        seedEvents(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first schema. Migrations will be added here when the schema changes.
    }

    private void seedChallenges(SQLiteDatabase db) {
        insertChallenge(db, "c1", "Use a reusable bottle today",
                "Carry your own bottle and refill it at the campus water points instead of buying packaged water.",
                "Green", 50);
        insertChallenge(db, "c2", "Walk or cycle to college",
                "Skip the auto or bike for your commute today. Take a photo on the way.",
                "Health", 30);
        insertChallenge(db, "c3", "Share notes with juniors",
                "Help a junior with notes or a doubt from a subject you have already cleared.",
                "Community", 40);
        insertChallenge(db, "c4", "Avoid plastic for a day",
                "No plastic bags, straws or single-use cups. Carry a cloth bag and your own cup.",
                "Green", 50);
        insertChallenge(db, "c5", "Take the stairs all day",
                "No lifts today, even to the fourth floor labs.",
                "Health", 20);
        insertChallenge(db, "c6", "Switch off unused lights and fans",
                "Turn off lights, fans and projectors when you leave a classroom or lab.",
                "Green", 25);
        insertChallenge(db, "c7", "Segregate your waste",
                "Use the wet and dry bins correctly in the canteen and hostel.",
                "Green", 30);
        insertChallenge(db, "c8", "Donate old books or clothes",
                "Drop off books, stationery or clothes at the NSS collection box.",
                "Community", 60);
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

    private void seedPeers(SQLiteDatabase db) {
        insertPeer(db, "Aarav Mehta", "CSE, 3rd year", 455);
        insertPeer(db, "Sneha Iyer", "ECE, 2nd year", 390);
        insertPeer(db, "Rohan Gupta", "Mechanical, 4th year", 315);
        insertPeer(db, "Priya Nair", "IT, 3rd year", 270);
        insertPeer(db, "Ishaan Verma", "CSE, 1st year", 205);
        insertPeer(db, "Ananya Singh", "Civil, 2nd year", 160);
        insertPeer(db, "Kabir Joshi", "EEE, 3rd year", 115);
        insertPeer(db, "Meera Pillai", "Biotech, 1st year", 70);
    }

    private void insertPeer(SQLiteDatabase db, String name, String department, int points) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("department", department);
        v.put("points", points);
        db.insert(T_PEERS, null, v);
    }

    /** Events are scheduled relative to the install date so the demo always has upcoming ones. */
    private void seedEvents(SQLiteDatabase db) {
        insertEvent(db, "Campus clean-up drive",
                "Gloves and bags provided. Meet the NSS volunteers at the main gate.",
                daysFromNow(3, 10, 0), "Main gate", 45);
        insertEvent(db, "Eco-awareness seminar",
                "Talk on e-waste and campus energy use by the Environmental Science department.",
                daysFromNow(6, 14, 0), "Main auditorium", 120);
        insertEvent(db, "Tree plantation near the hostel",
                "Plant 100 saplings along the hostel road with the Green Club.",
                daysFromNow(10, 7, 30), "Boys hostel road", 38);
        insertEvent(db, "E-waste collection day",
                "Bring old chargers, earphones and batteries for safe recycling.",
                daysFromNow(14, 11, 0), "Library foyer", 64);
    }

    private long daysFromNow(int days, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, days);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private void insertEvent(SQLiteDatabase db, String title, String description, long startsAt,
                             String location, int attendees) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("description", description);
        v.put("starts_at", startsAt);
        v.put("location", location);
        v.put("base_attendees", attendees);
        db.insert(T_EVENTS, null, v);
    }
}
