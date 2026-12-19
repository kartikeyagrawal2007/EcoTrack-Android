// Usage: node scripts/export-credits.js 2026-08-01 2026-12-31 > credits.csv
// Lists approved proofs per student in the date range and the credits earned (see lib/credits.js).
const admin = require("firebase-admin");
const { creditsFor, csvCell } = require("../lib/credits");

const [from, to] = process.argv.slice(2);
if (!from || !to) { console.error("Usage: node scripts/export-credits.js <from> <to>"); process.exit(1); }
admin.initializeApp();
const db = admin.firestore();

(async () => {
  const snap = await db.collection("completions").where("status", "==", "approved").get();
  const byUid = new Map();
  for (const d of snap.docs) {
    const c = d.data();
    if (c.date < from || c.date > to) continue;
    const row = byUid.get(c.uid) || { points: 0, proofs: 0 };
    row.points += c.points; row.proofs += 1;
    byUid.set(c.uid, row);
  }
  console.log("uid,name,phone,department,year,approved_proofs,approved_points,credits");
  for (const [uid, r] of byUid) {
    const u = (await db.collection("users").doc(uid).get()).data() || {};
    console.log([uid, u.name, u.phone, u.department, u.year, r.proofs, r.points, creditsFor(r.points)]
      .map(csvCell).join(","));
  }
  await db.collection("audit").add({ action: "export", from, to, rows: byUid.size, at: admin.firestore.FieldValue.serverTimestamp() });
})().catch((e) => { console.error(e.message); process.exit(1); });
