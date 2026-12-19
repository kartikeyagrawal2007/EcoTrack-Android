const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();
const FieldValue = admin.firestore.FieldValue;

function audit(action, completionId, extra) {
  return db.collection("audit").add({ action, completionId, at: FieldValue.serverTimestamp(), ...extra });
}

/** Flags a proof whose photo hash was already used by any other completion. */
exports.onCompletionCreated = onDocumentCreated("completions/{id}", async (event) => {
  const data = event.data.data();
  if (!data.hash) return;
  const same = await db.collection("completions").where("hash", "==", data.hash).limit(5).get();
  const duplicate = same.docs.some((d) => d.id !== event.params.id);
  if (duplicate) await event.data.ref.update({ duplicate: true });
  await audit("submitted", event.params.id, { uid: data.uid, duplicate });
});

/**
 * Runs when faculty decide a proof. Approved: the points count towards college credit.
 * Rejected: the points are taken back off the leaderboard total.
 */
exports.onCompletionReviewed = onDocumentUpdated("completions/{id}", async (event) => {
  const before = event.data.before.data();
  const after = event.data.after.data();
  if (before.status !== "pending" || !["approved", "rejected"].includes(after.status)) return;
  const userRef = db.collection("users").doc(after.uid);
  await db.runTransaction(async (tx) => {
    const user = await tx.get(userRef);
    if (!user.exists) return;
    if (after.status === "approved") {
      tx.update(userRef, { approvedPoints: FieldValue.increment(after.points) });
    } else {
      const now = user.get("points") || 0;
      tx.update(userRef, { points: Math.max(0, now - after.points) });
    }
  });
  await audit(after.status, event.params.id, {
    uid: after.uid, reviewedBy: after.reviewedBy || "", reason: after.reason || "",
  });
});
