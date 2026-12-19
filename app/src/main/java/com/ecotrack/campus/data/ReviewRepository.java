package com.ecotrack.campus.data;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/** Faculty review of proof photos. Only accounts with the admin claim can use this. */
public class ReviewRepository {

    public static final class Pending {
        public String id;
        public String userName;
        public Map<String, Object> data;
        public byte[] image;
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    /** Loads the oldest proof waiting for review, or null when none is waiting. */
    public void next(EcoRepository.Callback<Pending> callback) {
        db.collection("completions").whereEqualTo("status", "pending").limit(1).get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        callback.onSuccess(null);
                        return;
                    }
                    DocumentSnapshot doc = snap.getDocuments().get(0);
                    String uid = String.valueOf(doc.getString("uid"));
                    Tasks.whenAllComplete(
                            db.collection("proofs").document(doc.getId()).get(),
                            db.collection("users").document(uid).get()
                    ).addOnSuccessListener(results -> {
                        Pending p = new Pending();
                        p.id = doc.getId();
                        p.data = doc.getData();
                        DocumentSnapshot proof = (DocumentSnapshot) results.get(0).getResult();
                        DocumentSnapshot user = (DocumentSnapshot) results.get(1).getResult();
                        Blob blob = proof != null ? proof.getBlob("image") : null;
                        p.image = blob != null ? blob.toBytes() : null;
                        String name = user != null ? user.getString("name") : null;
                        p.userName = name != null ? name : uid;
                        callback.onSuccess(p);
                    }).addOnFailureListener(callback::onError);
                })
                .addOnFailureListener(callback::onError);
    }

    public void review(String completionId, boolean approve, String reason, String adminUid,
                       EcoRepository.Callback<Boolean> callback) {
        db.collection("completions").document(completionId)
                .update("status", approve ? "approved" : "rejected",
                        "reviewedBy", adminUid,
                        "reviewedAt", FieldValue.serverTimestamp(),
                        "reason", reason == null ? "" : reason)
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(callback::onError);
    }
}
