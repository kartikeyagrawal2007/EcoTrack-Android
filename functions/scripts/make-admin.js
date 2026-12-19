// Usage: node scripts/make-admin.js <firebase-uid>
// Needs GOOGLE_APPLICATION_CREDENTIALS pointing to a service-account key for the project.
const admin = require("firebase-admin");
const uid = process.argv[2];
if (!uid) { console.error("Usage: node scripts/make-admin.js <uid>"); process.exit(1); }
admin.initializeApp();
admin.auth().setCustomUserClaims(uid, { admin: true })
  .then(() => console.log(`Admin claim set for ${uid}. They must log out and in again.`))
  .catch((e) => { console.error(e.message); process.exit(1); });
