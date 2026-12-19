package com.ecotrack.campus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.ecotrack.campus.model.CampusEvent;
import com.ecotrack.campus.model.Challenge;
import com.ecotrack.campus.model.Completion;
import com.ecotrack.campus.model.LeaderboardEntry;
import com.ecotrack.campus.model.LeaderboardResult;
import com.ecotrack.campus.model.User;
import com.ecotrack.campus.util.CompletionUtils;
import com.ecotrack.campus.util.EventUtils;
import com.ecotrack.campus.util.ImageUtils;
import com.ecotrack.campus.util.LeaderboardUtils;
import com.ecotrack.campus.util.UserUtils;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Single entry point the UI uses to read and write app data. */
public class EcoRepository {

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public static final class SignInOutcome {
        private final User user;
        private final boolean alreadyExisted;

        public SignInOutcome(User user, boolean alreadyExisted) {
            this.user = user;
            this.alreadyExisted = alreadyExisted;
        }

        public User getUser() { return user; }
        public boolean isAlreadyExisted() { return alreadyExisted; }
    }

    private static final String COL_USERS = "users";
    private static final String COL_CHALLENGES = "challenges";
    private static final String COL_COMPLETIONS = "completions";
    private static final String COL_PROOFS = "proofs";
    private static final String COL_EVENTS = "events";
    private static final String COL_RSVPS = "rsvps";
    public static final int LEADERBOARD_LIMIT = 20;

    private final EcoDbHelper dbHelper;
    private final FirebaseFirestore firestore;

    public EcoRepository(Context context) {
        dbHelper = EcoDbHelper.getInstance(context);
        firestore = FirebaseFirestore.getInstance();
    }

    // ---------- Users (Firestore source of truth + firebase_uid-keyed SQLite mirror) ----------

    /**
     * Fetches the authoritative user profile (including points) from {@code users/{uid}} in
     * Firestore and keeps the local SQLite mirror row synced by {@code firebase_uid}.
     */
    public void getUser(String firebaseUid, Callback<User> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        firestore.collection(COL_USERS)
                .document(firebaseUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    User localFallback = findUserByFirebaseUid(firebaseUid);
                    if (!snapshot.exists()) {
                        callback.onSuccess(localFallback);
                        return;
                    }
                    callback.onSuccess(mirrorUserSnapshot(firebaseUid, "", snapshot, localFallback));
                })
                .addOnFailureListener(callback::onError);
    }

    /**
     * On sign-up after Firebase Auth succeeds: if {@code users/{uid}} already exists, keeps it
     * untouched (preserving points) and returns {@code alreadyExisted = true}; otherwise creates
     * {@code users/{uid}} with {@code points = 0}.
     */
    public void signUpOrLoadExisting(String firebaseUid, String name, String phone,
                                     String department, String year,
                                     Callback<SignInOutcome> callback) {
        String cleanName = name.trim();
        DocumentReference userDoc = firestore.collection(COL_USERS).document(firebaseUid);
        userDoc.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                User existing = mirrorUserSnapshot(
                        firebaseUid, phone, snapshot, findUserByFirebaseUid(firebaseUid));
                callback.onSuccess(new SignInOutcome(existing, true));
                return;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("name", cleanName);
            data.put("phone", phone);
            data.put("department", department);
            data.put("year", year);
            data.put("points", 0);
            userDoc.set(data)
                    .addOnSuccessListener(unused -> {
                        User local = upsertLocalUser(firebaseUid, cleanName, phone,
                                UserUtils.formatDepartment(department, year));
                        callback.onSuccess(new SignInOutcome(local, false));
                    })
                    .addOnFailureListener(callback::onError);
        }).addOnFailureListener(callback::onError);
    }

    /**
     * Fetches {@code users/{uid}} from Firestore on log-in without overwriting points.
     * Returns {@code null} if {@code users/{uid}} does not exist.
     */
    public void syncSignedInUser(String firebaseUid, String phone, Callback<User> callback) {
        DocumentReference userDoc = firestore.collection(COL_USERS).document(firebaseUid);
        userDoc.get().addOnSuccessListener(snapshot -> {
            if (!snapshot.exists()) {
                callback.onSuccess(null);
                return;
            }
            User localMatch = findUserByFirebaseUid(firebaseUid);
            callback.onSuccess(mirrorUserSnapshot(firebaseUid, phone, snapshot, localMatch));
        }).addOnFailureListener(callback::onError);
    }

    private User mirrorUserSnapshot(String firebaseUid, String fallbackPhone,
                                    DocumentSnapshot snapshot, User localFallback) {
        Long pts = snapshot.getLong("points");
        int points = pts != null ? pts.intValue() : 0;
        String resolvedPhone = snapshot.getString("phone");
        if (resolvedPhone == null || resolvedPhone.trim().isEmpty()) {
            resolvedPhone = fallbackPhone;
        }
        User resolved = UserUtils.fromFirestore(
                firebaseUid,
                snapshot.getString("name"),
                resolvedPhone,
                snapshot.getString("department"),
                snapshot.getString("year"),
                points,
                localFallback);
        if (resolved == null) return localFallback;
        User mirrored = upsertLocalUser(
                firebaseUid, resolved.getName(), resolved.getPhone(), resolved.getDepartment());
        return new User(
                mirrored.getId(),
                firebaseUid,
                resolved.getName(),
                resolved.getPhone(),
                resolved.getDepartment(),
                points);
    }

    private User upsertLocalUser(String firebaseUid, String name, String phone, String fullDepartment) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        User existing = findUserByFirebaseUid(firebaseUid);
        if (existing != null) {
            ContentValues v = new ContentValues();
            v.put("firebase_uid", firebaseUid);
            v.put("name", name.trim());
            v.put("phone", phone);
            v.put("department", fullDepartment);
            db.update(EcoDbHelper.T_USERS, v, "id = ?", new String[]{String.valueOf(existing.getId())});
            return getUser(existing.getId());
        }
        try {
            long id = createUser(firebaseUid, name, phone, fullDepartment);
            return getUser(id);
        } catch (SQLiteConstraintException e) {
            // Legacy v1-v3 schemas had UNIQUE(phone); remove any older user row with a different uid.
            db.delete(EcoDbHelper.T_USERS,
                    "phone = ? AND (firebase_uid IS NULL OR firebase_uid != ?)",
                    new String[]{phone, firebaseUid});
            long id = createUser(firebaseUid, name, phone, fullDepartment);
            return getUser(id);
        }
    }

    public User findUserByFirebaseUid(String firebaseUid) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) return null;
        try (Cursor c = dbHelper.getReadableDatabase().query(EcoDbHelper.T_USERS, null,
                "firebase_uid = ?", new String[]{firebaseUid}, null, null, null)) {
            return c.moveToFirst() ? readUser(c) : null;
        }
    }

    public User getUser(long id) {
        try (Cursor c = dbHelper.getReadableDatabase().query(EcoDbHelper.T_USERS, null,
                "id = ?", new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? readUser(c) : null;
        }
    }

    public long createUser(String firebaseUid, String name, String phone, String department) {
        ContentValues v = new ContentValues();
        v.put("firebase_uid", firebaseUid);
        v.put("name", name.trim());
        v.put("phone", phone);
        v.put("department", department);
        v.put("created_at", System.currentTimeMillis());
        return dbHelper.getWritableDatabase().insertOrThrow(EcoDbHelper.T_USERS, null, v);
    }

    private User readUser(Cursor c) {
        int uidIndex = c.getColumnIndex("firebase_uid");
        String firebaseUid = uidIndex >= 0 && !c.isNull(uidIndex) ? c.getString(uidIndex) : null;
        return new User(
                c.getLong(c.getColumnIndexOrThrow("id")),
                firebaseUid,
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("phone")),
                c.getString(c.getColumnIndexOrThrow("department")));
    }

    // ---------- Challenges & Completions (Firestore) ----------

    /**
     * Reads challenges from Firestore (seeding the 8 default challenges once if empty)
     * and marks each with whether {@code firebaseUid} completed it today in Firestore.
     */
    public void getChallenges(String firebaseUid, Callback<List<Challenge>> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        fetchChallengeCatalog(new Callback<List<Challenge>>() {
            @Override
            public void onSuccess(List<Challenge> catalog) {
                fetchUserCompletionDocs(firebaseUid, catalog, new Callback<List<Completion>>() {
                    @Override
                    public void onSuccess(List<Completion> completions) {
                        Set<String> completedToday = CompletionUtils.completedChallengeIdsForDate(
                                completions, LocalDate.now());
                        for (Challenge ch : catalog) {
                            ch.setCompletedToday(completedToday.contains(ch.getId()));
                        }
                        callback.onSuccess(catalog);
                    }

                    @Override
                    public void onError(Exception e) {
                        callback.onError(e);
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }

    private void fetchChallengeCatalog(Callback<List<Challenge>> callback) {
        CollectionReference ref = firestore.collection(COL_CHALLENGES);
        ref.orderBy(FieldPath.documentId()).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        if (snapshot.getMetadata().isFromCache()) {
                            callback.onError(new IllegalStateException(
                                    "Cannot load challenges while offline."));
                            return;
                        }
                        seedChallengesInFirestore(ref, callback);
                    } else {
                        callback.onSuccess(mapChallengeDocs(snapshot));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    private void seedChallengesInFirestore(CollectionReference ref, Callback<List<Challenge>> callback) {
        List<Challenge> defaults = EcoDbHelper.defaultChallenges();
        WriteBatch batch = firestore.batch();
        for (Challenge ch : defaults) {
            Map<String, Object> doc = new HashMap<>();
            doc.put("title", ch.getTitle());
            doc.put("description", ch.getDescription());
            doc.put("category", ch.getCategory());
            doc.put("points", ch.getPoints());
            batch.set(ref.document(ch.getId()), doc);
        }
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(defaults))
                .addOnFailureListener(e -> {
                    if (e instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) e).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        callback.onSuccess(defaults);
                    } else {
                        callback.onError(e);
                    }
                });
    }

    private List<Challenge> mapChallengeDocs(QuerySnapshot snapshot) {
        List<Challenge> list = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            String title = doc.getString("title");
            String description = doc.getString("description");
            String category = doc.getString("category");
            Long points = doc.getLong("points");
            if (title == null || description == null || category == null || points == null) {
                continue;
            }
            list.add(new Challenge(doc.getId(), title, description, category, points.intValue()));
        }
        return list;
    }

    private void fetchUserCompletionDocs(String firebaseUid, List<Challenge> catalog,
                                         Callback<List<Completion>> callback) {
        Map<String, Challenge> byId = new HashMap<>();
        for (Challenge ch : EcoDbHelper.defaultChallenges()) {
            byId.put(ch.getId(), ch);
        }
        for (Challenge ch : catalog) {
            byId.put(ch.getId(), ch);
        }

        firestore.collection(COL_COMPLETIONS)
                .whereEqualTo("uid", firebaseUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Completion> completions = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String challengeId = doc.getString("challengeId");
                        String date = doc.getString("date");
                        String proofPath = doc.getString("proofPath");
                        String status = doc.getString("status");
                        Long pts = doc.getLong("points");
                        if (challengeId == null || date == null) continue;
                        Challenge meta = byId.get(challengeId);
                        String title = meta != null ? meta.getTitle() : challengeId;
                        String category = meta != null ? meta.getCategory() : Challenge.CATEGORY_GREEN;
                        int points = pts != null ? pts.intValue() : (meta != null ? meta.getPoints() : 0);
                        Completion done = new Completion(
                                0L, challengeId, title, category, date, proofPath, points);
                        if (status != null) done.setStatus(status);
                        completions.add(done);
                    }
                    callback.onSuccess(completions);
                })
                .addOnFailureListener(callback::onError);
    }

    /**
     * Records a completion in {@code completions/{uid}_{challengeId}_{yyyy-MM-dd}}, stores the
     * compressed JPEG proof in {@code proofs/{id}}, and increments {@code users/{uid}.points} in
     * a single transaction. Returns {@code false} if already completed today without modifying points.
     */
    public void completeChallenge(String firebaseUid, Challenge challenge, byte[] proofBytes,
                                  Map<String, Object> meta, Callback<Boolean> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        if (proofBytes == null || proofBytes.length == 0) {
            callback.onError(new IllegalArgumentException("Proof photo is required."));
            return;
        }
        if (proofBytes.length > ImageUtils.MAX_PROOF_BYTES) {
            callback.onError(new IllegalArgumentException("Proof photo exceeds 200 KB limit."));
            return;
        }

        LocalDate date = LocalDate.now();
        String docId = CompletionUtils.documentId(firebaseUid, challenge.getId(), date);
        String proofPath = CompletionUtils.proofDocumentPath(docId);
        DocumentReference completionDoc = firestore.collection(COL_COMPLETIONS).document(docId);
        DocumentReference proofDoc = firestore.collection(COL_PROOFS).document(docId);
        DocumentReference userDoc = firestore.collection(COL_USERS).document(firebaseUid);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot existing = transaction.get(completionDoc);
            if (existing.exists()) {
                return false;
            }
            if (!transaction.get(userDoc).exists()) {
                throw new IllegalStateException("Profile not found. Please log in again.");
            }

            Map<String, Object> completionData = new HashMap<>();
            completionData.put("uid", firebaseUid);
            completionData.put("challengeId", challenge.getId());
            completionData.put("date", date.toString());
            completionData.put("proofPath", proofPath);
            completionData.put("points", challenge.getPoints());
            completionData.putAll(meta);
            long capturedMillis = (Long) completionData.remove("capturedAtMillis");
            completionData.put("capturedAt", new Timestamp(new java.util.Date(capturedMillis)));
            completionData.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(completionDoc, completionData);

            Map<String, Object> proofData = new HashMap<>();
            proofData.put("uid", firebaseUid);
            proofData.put("completionId", docId);
            proofData.put("image", Blob.fromBytes(proofBytes));
            proofData.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(proofDoc, proofData);

            // Security rules only accept a points change that matches the completion
            // created in this same write, named by lastCompletionId.
            transaction.update(userDoc,
                    "points", FieldValue.increment(challenge.getPoints()),
                    "lastCompletionId", docId);
            return true;
        }).addOnSuccessListener(callback::onSuccess).addOnFailureListener(callback::onError);
    }

    /** Fetches the JPEG bytes for a single {@code proofs/{proofId}} document. */
    public void getProofBytes(String proofId, Callback<byte[]> callback) {
        if (proofId == null || proofId.trim().isEmpty()) {
            callback.onSuccess(null);
            return;
        }
        firestore.collection(COL_PROOFS)
                .document(proofId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onSuccess(null);
                        return;
                    }
                    Blob blob = snapshot.getBlob("image");
                    callback.onSuccess(blob != null ? blob.toBytes() : null);
                })
                .addOnFailureListener(callback::onError);
    }

    // ---------- Stats & History (Firestore) ----------

    public void getTotalPoints(String firebaseUid, Callback<Integer> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        firestore.collection(COL_USERS)
                .document(firebaseUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Long pts = snapshot.getLong("points");
                    callback.onSuccess(pts != null ? pts.intValue() : 0);
                })
                .addOnFailureListener(callback::onError);
    }

    public void getHistory(String firebaseUid, Callback<List<Completion>> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        fetchChallengeCatalog(new Callback<List<Challenge>>() {
            @Override
            public void onSuccess(List<Challenge> catalog) {
                fetchUserCompletionDocs(firebaseUid, catalog, new Callback<List<Completion>>() {
                    @Override
                    public void onSuccess(List<Completion> completions) {
                        callback.onSuccess(CompletionUtils.sortNewestFirst(completions));
                    }

                    @Override
                    public void onError(Exception e) {
                        callback.onError(e);
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }

    /** The highlighted challenge rotates daily so everyone on campus sees the same one. */
    public static int featuredIndex(int challengeCount) {
        if (challengeCount == 0) return -1;
        return LocalDate.now().getDayOfYear() % challengeCount;
    }

    // ---------- Leaderboard (Firestore users, top 20) ----------

    /**
     * Observes the top 20 users in Firestore ordered by points descending (ties broken by name).
     * When {@code firebaseUid} is outside the top 20, fetches their document and rank separately.
     */
    public ListenerRegistration observeLeaderboard(String firebaseUid,
                                                    Callback<LeaderboardResult> callback) {
        return firestore.collection(COL_USERS)
                .orderBy("points", Query.Direction.DESCENDING)
                .limit(LEADERBOARD_LIMIT)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error);
                        return;
                    }
                    if (snapshot == null) return;
                    if (snapshot.isEmpty() && snapshot.getMetadata().isFromCache()) {
                        callback.onError(new IllegalStateException(
                                "Cannot load leaderboard while offline."));
                        return;
                    }

                    List<LeaderboardEntry> raw = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        boolean isMe = firebaseUid != null && firebaseUid.equals(doc.getId());
                        LeaderboardEntry entry = toLeaderboardEntry(doc, isMe);
                        if (entry != null) raw.add(entry);
                    }
                    List<LeaderboardEntry> top = LeaderboardUtils.rankEntries(raw, LEADERBOARD_LIMIT);
                    LeaderboardEntry me = LeaderboardUtils.findCurrentUser(top);

                    if (me != null || firebaseUid == null || firebaseUid.trim().isEmpty()) {
                        callback.onSuccess(new LeaderboardResult(top, me, me != null));
                        return;
                    }

                    fetchOutsideTopUser(firebaseUid, top, callback);
                });
    }

    private void fetchOutsideTopUser(String firebaseUid, List<LeaderboardEntry> top,
                                     Callback<LeaderboardResult> callback) {
        firestore.collection(COL_USERS)
                .document(firebaseUid)
                .get()
                .addOnSuccessListener(userSnap -> {
                    LeaderboardEntry me = userSnap.exists() ? toLeaderboardEntry(userSnap, true) : null;
                    if (me == null) {
                        callback.onSuccess(new LeaderboardResult(top, null, false));
                        return;
                    }
                    firestore.collection(COL_USERS)
                            .whereGreaterThan("points", me.getPoints())
                            .count()
                            .get(AggregateSource.SERVER)
                            .addOnSuccessListener(countSnap -> {
                                int rank = Math.max((int) countSnap.getCount() + 1,
                                        LEADERBOARD_LIMIT + 1);
                                me.setRank(rank);
                                callback.onSuccess(new LeaderboardResult(top, me, false));
                            })
                            .addOnFailureListener(ignored ->
                                    callback.onSuccess(new LeaderboardResult(top, me, false)));
                })
                .addOnFailureListener(ignored ->
                        callback.onSuccess(new LeaderboardResult(top, null, false)));
    }

    private LeaderboardEntry toLeaderboardEntry(DocumentSnapshot doc, boolean isCurrentUser) {
        String name = doc.getString("name");
        if (name == null || name.trim().isEmpty()) return null;
        String department = UserUtils.formatDepartment(
                doc.getString("department"), doc.getString("year"));
        Long pts = doc.getLong("points");
        int points = pts != null ? pts.intValue() : 0;
        return new LeaderboardEntry(name, department, points, isCurrentUser);
    }

    // ---------- Events & RSVP (Firestore) ----------

    /**
     * Observes upcoming campus events in Firestore ordered by {@code startsAt} ascending,
     * and checks {@code events/{id}/rsvps/{uid}} for each event to mark whether the user is going.
     */
    public ListenerRegistration observeUpcomingEvents(String firebaseUid,
                                                      Callback<List<CampusEvent>> callback) {
        final boolean[] active = {true};
        final int[] generation = {0};

        ListenerRegistration registration = firestore.collection(COL_EVENTS)
                .whereGreaterThanOrEqualTo("startsAt", Timestamp.now())
                .orderBy("startsAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (!active[0]) return;
                    if (error != null) {
                        callback.onError(error);
                        return;
                    }
                    if (snapshot == null) return;
                    if (snapshot.isEmpty()) {
                        if (snapshot.getMetadata().isFromCache()) {
                            callback.onError(new IllegalStateException(
                                    "Cannot load events while offline."));
                        } else {
                            callback.onSuccess(Collections.emptyList());
                        }
                        return;
                    }

                    final int currentGen = ++generation[0];
                    List<DocumentSnapshot> docs = new ArrayList<>();
                    List<Task<DocumentSnapshot>> rsvpTasks = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String title = doc.getString("title");
                        Timestamp startsAt = doc.getTimestamp("startsAt");
                        if (title == null || startsAt == null) continue;
                        docs.add(doc);
                        if (firebaseUid != null && !firebaseUid.trim().isEmpty()) {
                            rsvpTasks.add(doc.getReference()
                                    .collection(COL_RSVPS)
                                    .document(firebaseUid)
                                    .get());
                        }
                    }

                    if (docs.isEmpty()) {
                        callback.onSuccess(Collections.emptyList());
                        return;
                    }

                    if (rsvpTasks.isEmpty()) {
                        List<CampusEvent> events = new ArrayList<>(docs.size());
                        for (DocumentSnapshot doc : docs) {
                            events.add(toCampusEvent(doc, false));
                        }
                        callback.onSuccess(EventUtils.filterUpcomingAndSort(
                                events, System.currentTimeMillis()));
                        return;
                    }

                    Tasks.whenAllComplete(rsvpTasks).addOnCompleteListener(all -> {
                        if (!active[0] || currentGen != generation[0]) return;
                        List<CampusEvent> events = new ArrayList<>(docs.size());
                        for (int i = 0; i < docs.size(); i++) {
                            Task<DocumentSnapshot> t = rsvpTasks.get(i);
                            boolean going = t.isSuccessful()
                                    && t.getResult() != null
                                    && t.getResult().exists();
                            events.add(toCampusEvent(docs.get(i), going));
                        }
                        callback.onSuccess(EventUtils.filterUpcomingAndSort(
                                events, System.currentTimeMillis()));
                    });
                });

        return () -> {
            active[0] = false;
            registration.remove();
        };
    }

    private CampusEvent toCampusEvent(DocumentSnapshot doc, boolean going) {
        String title = doc.getString("title");
        String description = doc.getString("description");
        String location = doc.getString("location");
        Timestamp startsAt = doc.getTimestamp("startsAt");
        Long attendees = doc.getLong("attendees");
        long millis = startsAt != null ? startsAt.toDate().getTime() : 0L;
        int count = attendees != null ? Math.max(0, attendees.intValue()) : 0;
        return new CampusEvent(
                doc.getId(),
                title != null ? title : "",
                description != null ? description : "",
                millis,
                location != null ? location : "",
                count,
                going);
    }

    /**
     * Atomically toggles {@code events/{eventId}/rsvps/{uid}} and updates
     * {@code events/{eventId}.attendees} by +1 or -1 in a single Firestore transaction.
     * Returns {@code true} if the user is now going.
     */
    public void toggleRsvp(String firebaseUid, String eventId, Callback<Boolean> callback) {
        if (firebaseUid == null || firebaseUid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User not signed in."));
            return;
        }
        if (eventId == null || eventId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid event."));
            return;
        }
        DocumentReference eventDoc = firestore.collection(COL_EVENTS).document(eventId);
        DocumentReference rsvpDoc = eventDoc.collection(COL_RSVPS).document(firebaseUid);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot eventSnap = transaction.get(eventDoc);
            if (!eventSnap.exists()) {
                throw new IllegalStateException("Event no longer exists.");
            }
            DocumentSnapshot rsvpSnap = transaction.get(rsvpDoc);
            Long currentAttendees = eventSnap.getLong("attendees");
            long count = currentAttendees != null ? currentAttendees : 0L;

            if (rsvpSnap.exists()) {
                if (count <= 0) {
                    throw new IllegalStateException("Attendee count cannot be negative.");
                }
                transaction.delete(rsvpDoc);
                transaction.update(eventDoc, "attendees", FieldValue.increment(-1));
                return false;
            } else {
                Map<String, Object> rsvpData = new HashMap<>();
                rsvpData.put("uid", firebaseUid);
                rsvpData.put("createdAt", FieldValue.serverTimestamp());
                transaction.set(rsvpDoc, rsvpData);
                transaction.update(eventDoc, "attendees", FieldValue.increment(1));
                return true;
            }
        }).addOnSuccessListener(callback::onSuccess).addOnFailureListener(callback::onError);
    }
}
