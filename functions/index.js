const { onRequest, onCall, HttpsError } = require("firebase-functions/v2/https");
const logger = require("firebase-functions/logger");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, Timestamp, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const functionsV1 = require("firebase-functions/v1");
const { verifyCallback } = require("./ssv");
const { onDocumentWritten, onDocumentCreated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const { finishedOnboarding, FOUNDING_LIMIT } = require("./founding");
const { createHash } = require("crypto");
const { GoogleAuth } = require("google-auth-library");
const { PACKAGE_NAME, validTipRequest, tipCounts } = require("./tips");
const { grantAdHour } = require("./adHours");
const { DEFAULT_FROM_EMAIL, buildFeedbackEmail, sendViaResend } = require("./feedback");
const {
  VALID_MUSCLES,
  VALID_LOAD_MODES,
  verifyAdminBearer,
  sanitizeContributorName,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  editCatalogExercise,
  withoutContributor,
  hasLatinLetters,
  sanitizeAdminNote,
  buildApprovalPushMessage,
  buildNotePushMessage,
  buildSubmissionEmail,
  buildContentReportEmail,
  normalizeSplitCode,
  sanitizePublicSplit,
} = require("./community");

initializeApp();
const db = getFirestore();

/**
 * AdMob rewarded-ad callback. The app sets the signed-in Firebase uid as the SSV user id, so a
 * verified callback grants that account one hour of Pro. Only this function writes Pro time;
 * Firestore rules stop the app from writing it.
 */
exports.admobReward = onRequest({ region: "us-central1", invoker: "public", maxInstances: 5 }, async (req, res) => {
  const rawQuery = req.originalUrl.includes("?") ? req.originalUrl.slice(req.originalUrl.indexOf("?") + 1) : "";
  const uid = req.query.user_id;
  const transactionId = req.query.transaction_id;

  const verified = await verifyCallback(rawQuery).catch((e) => {
    logger.error("SSV key fetch failed", e);
    return null;
  });
  if (verified === null) {
    // Couldn't reach Google's keys: 503 so AdMob retries later
    res.status(503).send("try again");
    return;
  }
  if (!verified) {
    logger.warn("SSV signature rejected", {
      originalUrl: req.originalUrl.slice(0, 600),
      keyId: req.query.key_id,
      params: Object.keys(req.query),
    });
    res.status(rawQuery ? 403 : 400).send("invalid signature");
    return;
  }
  // AdMob's "Verify URL" check in the console sends a signed request without a user
  if (!uid || !transactionId) {
    res.status(200).send("ok");
    return;
  }

  const userRef = db.collection("users").doc(String(uid));
  const result = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) return { granted: false, reason: "no_user" };
    const data = snap.data();
    const now = Date.now();
    const grant = grantAdHour(
      {
        untilMillis: data.proUntil?.toMillis?.() ?? 0,
        adTimes: (data.proAdTimes || []).map((t) => t.toMillis()),
        transactions: data.proAdTxns || [],
      },
      now,
      String(transactionId),
    );
    if (grant.granted) {
      tx.update(userRef, {
        proUntil: Timestamp.fromMillis(grant.untilMillis),
        proAdTimes: grant.adTimes.map((t) => Timestamp.fromMillis(t)),
        proAdTxns: grant.transactions,
      });
    }
    return grant;
  });

  logger.info("ad reward", { uid, transactionId, granted: result.granted, reason: result.reason });
  // 200 either way: the callback was genuine, retrying won't change a limit
  res.status(200).send(result.granted ? "granted" : result.reason);
});


// --- Founding members ---------------------------------------------------------------------------
// The number lives in founders/{uid}, not in the profile: every app version writes the profile
// (1.6.0 sign-up even replaces it whole), and no app version writes here. Accounts from before
// this rule were numbered once by sign-up order (meta/founding.backfilled); #1 to #16 keep theirs.

const foundingMeta = () => db.collection("meta").doc("founding");
const founderRef = (uid) => db.collection("founders").doc(uid);

/**
 * Gives the next founding number when an account finishes onboarding, while fewer than
 * FOUNDING_LIMIT have been given. Creating accounts alone (for example with a script calling the
 * Auth API) earns nothing; with App Check enforced on Firestore, only the real app can finish
 * onboarding.
 */
exports.numberFounder = onDocumentWritten({ document: "users/{uid}", region: "us-central1" }, async (event) => {
  if (!finishedOnboarding(event.data?.before?.data(), event.data?.after?.data())) return;
  const uid = event.params.uid;
  const result = await db.runTransaction(async (tx) => {
    const meta = await tx.get(foundingMeta());
    const existing = await tx.get(founderRef(uid));
    if (existing.exists) return "already";
    const count = meta.exists ? meta.data().count || 0 : 0;
    if (count >= FOUNDING_LIMIT) return "full";
    tx.set(founderRef(uid), { number: count + 1, at: Timestamp.now() });
    tx.set(foundingMeta(), { count: count + 1, limit: FOUNDING_LIMIT }, { merge: true });
    return `#${count + 1}`;
  });
  logger.info("founding", { uid, result });
});

/**
 * When an account is deleted (from the app, the console or anywhere else), everything it stored
 * goes with it: the profile, every subcollection under it (sets, workouts, records, measurements,
 * lists, exercises) and its founding number, which is never given to anyone else. recursiveDelete
 * also reaches sets under day documents that were never written themselves.
 * The app deletes the account first and leaves this to the server, so data can't be wiped while
 * the account survives.
 */
exports.deleteAccountData = functionsV1.region("us-central1").runWith({ timeoutSeconds: 300 })
  .auth.user().onDelete(async (user) => {
    await db.recursiveDelete(db.collection("users").doc(user.uid));
    await founderRef(user.uid).delete();
    const feedbackSnap = await db.collection("feedback").where("uid", "==", user.uid).get();
    const submissionsSnap = await db.collection("exerciseSubmissions").where("uid", "==", user.uid).get();
    const splitsSnap = await db.collection("sharedSplits").where("creatorUid", "==", user.uid).get();
    const reportsSnap = await db.collection("contentReports").where("reporterUid", "==", user.uid).get();
    // Approved exercises stay for everyone, but no longer with this person's name on them
    const publishedIds = submissionsSnap.docs.map((doc) => doc.data().publishedId).filter(Boolean);
    if (publishedIds.length > 0) {
      const catalogRef = db.collection("catalog").doc("community_exercises");
      await db.runTransaction(async (tx) => {
        const snap = await tx.get(catalogRef);
        if (snap.exists) tx.update(catalogRef, { exercises: withoutContributor(snap.data().exercises, publishedIds) });
      });
    }
    await Promise.all([
      ...reportsSnap.docs.map((doc) => doc.ref.update({ reporterUid: FieldValue.delete() })),
      ...feedbackSnap.docs.map((doc) => doc.ref.delete()),
      ...submissionsSnap.docs.map((doc) => doc.ref.delete()),
      ...splitsSnap.docs.map((doc) => doc.ref.delete()),
    ]);
    logger.info("account data deleted", {
      uid: user.uid,
      feedbackDeleted: feedbackSnap.size,
      submissionsDeleted: submissionsSnap.size,
      splitsDeleted: splitsSnap.size,
    });
  });

// --- Supporter tips -------------------------------------------------------------------------------

const playAuth = new GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] });

/** Google Play's record of a one-time purchase, or null when Play doesn't know the token. */
async function playPurchase(productId, purchaseToken) {
  const client = await playAuth.getClient();
  const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE_NAME}` +
    `/purchases/products/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}`;
  try {
    return (await client.request({ url })).data;
  } catch (e) {
    const status = e.response?.status;
    if (status === 400 || status === 404 || status === 410) return null; // unknown or expired token
    logger.error("Play purchase lookup failed", { status, message: e.message });
    throw new HttpsError("unavailable", "Couldn't reach Google Play; try again later.");
  }
}

/**
 * Counts a supporter tip only after Google Play confirms it was bought: the app sends the purchase
 * token, Play is asked directly, and each token counts once (tipPurchases/{sha256(token)}), so the
 * count can't be raised by writing to the profile or by sending the same purchase twice.
 * "unavailable" errors mean the app should keep the tip and try again later.
 */
exports.recordTip = onCall({ region: "us-central1", maxInstances: 5 }, async (req) => {
  const uid = req.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in to record a tip.");
  const { productId, purchaseToken } = req.data || {};
  if (!validTipRequest(productId, purchaseToken)) throw new HttpsError("invalid-argument", "Not a tip purchase.");

  const purchase = await playPurchase(productId, purchaseToken);
  if (!tipCounts(purchase)) {
    logger.warn("tip not counted", { uid, productId, state: purchase?.purchaseState ?? "unknown" });
    return { counted: false, reason: "not_purchased" };
  }

  const tipRef = db.collection("tipPurchases").doc(createHash("sha256").update(purchaseToken).digest("hex"));
  const counted = await db.runTransaction(async (tx) => {
    if ((await tx.get(tipRef)).exists) return false;
    tx.set(tipRef, { uid, productId, orderId: purchase.orderId ?? null, at: Timestamp.now() });
    tx.set(db.collection("users").doc(uid), { supporterTips: FieldValue.increment(1) }, { merge: true });
    return true;
  });
  logger.info("tip", { uid, productId, counted });
  return counted ? { counted: true } : { counted: false, reason: "duplicate" };
});

// --- In-app feedback email notifications ---------------------------------------------------------

const resendApiKey = defineSecret("RESEND_API_KEY");

/**
 * Forwards every newly submitted feedback/{feedbackId} document to support@dotsuite.dev via Resend
 * so you're alerted immediately and can hit Reply straight back to the user.
 */
exports.notifyFeedback = onDocumentCreated(
  { document: "feedback/{feedbackId}", region: "us-central1", secrets: [resendApiKey], maxInstances: 5 },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const feedbackId = event.params.feedbackId;
    const email = buildFeedbackEmail(feedbackId, snap.data());
    const from = process.env.FEEDBACK_FROM_EMAIL || DEFAULT_FROM_EMAIL;
    const result = await sendViaResend({ apiKey: resendApiKey.value(), from, email });
    await snap.ref.set({ notifiedAt: Timestamp.now(), resendId: result?.id ?? null }, { merge: true });
    logger.info("feedback notified", { feedbackId, category: snap.data()?.category, resendId: result?.id });
  },
);

// --- Community Exercise Catalog & UGC Moderation (v2.0.0) ---------------------------------------

/** Alerts support@dotsuite.dev whenever a user suggests a new exercise for the community catalog. */
exports.notifyExerciseSubmission = onDocumentCreated(
  { document: "exerciseSubmissions/{submissionId}", region: "us-central1", secrets: [resendApiKey], maxInstances: 5 },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const submissionId = event.params.submissionId;
    const data = snap.data() || {};
    const uid = String(data.uid || "").trim();
    if (uid) {
      const userSubs = await db.collection("exerciseSubmissions").where("uid", "==", uid).get();
      const pendingCount = userSubs.docs.filter((d) => (d.data()?.status || "pending") === "pending").length;
      if (pendingCount > 5) {
        logger.warn("exercise submission email suppressed (pending cap)", { submissionId, uid, pendingCount });
        await snap.ref.set({ emailSuppressed: "pending_limit" }, { merge: true });
        return;
      }
    }
    const email = buildSubmissionEmail(submissionId, data);
    const from = process.env.FEEDBACK_FROM_EMAIL || DEFAULT_FROM_EMAIL;
    const result = await sendViaResend({ apiKey: resendApiKey.value(), from, email });
    await snap.ref.set({ notifiedAt: Timestamp.now(), resendId: result?.id ?? null }, { merge: true });
    logger.info("exercise submission notified", { submissionId, name: data.name });
  },
);

/**
 * Atomically publishes an approved exercise into `catalog/community_exercises`, increments the
 * contributor's `approvedContributions`, grants +6 free Pro hours, stamps `rewardedAt` (idempotent),
 * and sends a localized FCM push notification thanking the contributor.
 *
 * [review] is what the admin decided (name, muscle, note...). It is saved in the same transaction as
 * the catalog entry, so a suggestion is never marked approved without being published.
 */
async function publishAndRewardApprovedSubmission(subRef, submissionData, review = {}) {
  const catalogRef = db.collection("catalog").doc("community_exercises");
  const uid = submissionData.uid;
  const userRef = uid ? db.collection("users").doc(String(uid)) : null;

  let rewarded = false;
  let publishedEntry = null;
  let notifyToken = "";
  let notifyLocale = submissionData.locale || "en";

  await db.runTransaction(async (tx) => {
    // Firestore requires ALL reads before ANY writes inside a transaction.
    const subSnap = await tx.get(subRef);
    const liveData = subSnap.data() || {};
    const catSnap = await tx.get(catalogRef);
    const userSnap = userRef ? await tx.get(userRef) : null;

    const userData = userSnap && userSnap.exists ? (userSnap.data() || {}) : {};
    const entry = buildCatalogExerciseEntry(submissionData);
    if (!entry) return;
    publishedEntry = entry;

    const currentList = catSnap.exists ? catSnap.data().exercises || [] : [];
    const updatedList = mergeCatalogExercises(currentList, entry);
    tx.set(catalogRef, { exercises: updatedList, updatedAt: Timestamp.now() }, { merge: true });

    const subUpdate = { ...review, publishedId: entry.id };
    if (entry.addedBy) subUpdate.addedBy = entry.addedBy;

    if (!liveData.rewardedAt) {
      if (userRef && userSnap && userSnap.exists) {
        const currentUntil = userData.proUntil?.toMillis?.() ?? 0;
        const nextUntil = grantContributorProHours(currentUntil, Date.now());
        tx.set(userRef, {
          approvedContributions: FieldValue.increment(1),
          proUntil: Timestamp.fromMillis(nextUntil),
        }, { merge: true });
        notifyToken = typeof userData.fcmToken === "string" ? userData.fcmToken.trim() : "";
        if (typeof userData.appLocale === "string" && userData.appLocale.trim()) {
          notifyLocale = userData.appLocale.trim();
        }
      }
      subUpdate.rewardedAt = Timestamp.now();
      rewarded = true;
    }

    tx.set(subRef, subUpdate, { merge: true });
  });

  if (!publishedEntry) return { published: false, reason: "invalid_entry" };

  let pushSent = false;
  if (rewarded && notifyToken) {
    try {
      const msg = buildApprovalPushMessage({
        name: publishedEntry.name,
        names: publishedEntry.names,
        locale: notifyLocale,
        note: submissionData.adminNote,
      });
      await getMessaging().send({
        token: notifyToken,
        notification: { title: msg.title, body: msg.body },
        data: {
          type: "exercise_approved",
          submissionId: subRef.id,
          exerciseId: publishedEntry.id,
          exerciseName: publishedEntry.name,
          openRoute: "exercise_list_screen?tab=community",
        },
        android: {
          priority: "high",
          notification: {
            channelId: "community_rewards",
            color: "#7C4DFF",
          },
        },
      });
      pushSent = true;
    } catch (e) {
      logger.warn("approval push failed", { submissionId: subRef.id, message: e.message });
    }
  }

  return {
    published: true,
    rewarded,
    pushSent,
    exerciseId: publishedEntry.id,
    addedBy: publishedEntry.addedBy || null,
  };
}

/**
 * Sends a reviewer's note to the person who suggested the exercise. noteKey matches
 * ExerciseSubmissionSummary.noteKey in the app, so the same note never alerts twice.
 */
async function sendNotePush(submissionId, submission, note, noteAt) {
  if (!note || !submission.uid) return false;
  const userSnap = await db.collection("users").doc(String(submission.uid)).get();
  const user = userSnap.exists ? (userSnap.data() || {}) : {};
  const token = typeof user.fcmToken === "string" ? user.fcmToken.trim() : "";
  if (!token) return false;
  try {
    const msg = buildNotePushMessage({
      name: submission.approvedName || submission.name,
      names: submission.names,
      locale: user.appLocale || submission.locale || "en",
      note,
    });
    await getMessaging().send({
      token,
      notification: { title: msg.title, body: msg.body },
      data: {
        type: "exercise_note",
        submissionId,
        noteKey: `${submissionId}:note:${noteAt.toMillis()}`,
        openRoute: "exercise_list_screen?tab=community",
      },
      android: { priority: "high", notification: { channelId: "community_rewards", color: "#7C4DFF" } },
    });
    return true;
  } catch (e) {
    logger.warn("note push failed", { submissionId, message: e.message });
    return false;
  }
}

/**
 * Backup trigger when an admin approves an exercise directly in Firebase Console (sets status = "approved").
 * Uses the same idempotent `rewardedAt` transaction as `adminShredzillaModeration`.
 */
exports.onExerciseSubmissionApproved = onDocumentWritten(
  { document: "exerciseSubmissions/{submissionId}", region: "us-central1", maxInstances: 5 },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!after || after.status !== "approved" || before?.status === "approved" || after.rewardedAt) return;

    const result = await publishAndRewardApprovedSubmission(event.data.after.ref, after);
    logger.info("exercise submission trigger processed", {
      submissionId: event.params.submissionId,
      ...result,
      uid: after.uid,
    });
  },
);

/** Google Play UGC compliance: alerts support@dotsuite.dev when a user reports a shared split or exercise. */
exports.notifyContentReport = onDocumentCreated(
  { document: "contentReports/{reportId}", region: "us-central1", secrets: [resendApiKey], maxInstances: 5 },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const reportId = event.params.reportId;
    const email = buildContentReportEmail(reportId, snap.data());
    const from = process.env.FEEDBACK_FROM_EMAIL || DEFAULT_FROM_EMAIL;
    const result = await sendViaResend({ apiKey: resendApiKey.value(), from, email });
    await snap.ref.set({ notifiedAt: Timestamp.now(), resendId: result?.id ?? null }, { merge: true });
    logger.info("content report notified", { reportId, targetId: snap.data()?.targetId });
  },
);

/**
 * Public read-only preview endpoint for `https://dotsuite.dev/split/{code}` so web visitors
 * without the app see a clean Glass preview of the split without exposing creatorUid or needing
 * Firebase credentials on Railway.
 */
exports.getSharedSplit = onRequest({ region: "us-central1", invoker: "public", cors: true, maxInstances: 10 }, async (req, res) => {
  if (req.method !== "GET") {
    res.status(405).json({ error: "method_not_allowed" });
    return;
  }
  const code = normalizeSplitCode(req.query.code || req.path.replace(/^\/+/, ""));
  if (!code) {
    res.status(400).json({ error: "invalid_code" });
    return;
  }
  const snap = await db.collection("sharedSplits").doc(code).get();
  if (!snap.exists) {
    res.status(404).json({ error: "not_found" });
    return;
  }
  const clean = sanitizePublicSplit(code, snap.data());
  if (!clean) {
    res.status(404).json({ error: "not_found" });
    return;
  }
  // Short, so a split its owner stops sharing disappears within a couple of minutes
  res.set("Cache-Control", "public, max-age=60, s-maxage=60");
  res.status(200).json(clean);
});

const shredzillaAdminSecret = defineSecret("SHREDZILLA_ADMIN_SECRET");

/**
 * Admin moderation bridge called server-to-server from dotsuite.dev/api/admin/shredzilla
 * (authenticated via timing-safe Bearer SHREDZILLA_ADMIN_SECRET).
 */
exports.adminShredzillaModeration = onRequest(
  { region: "us-central1", invoker: "public", secrets: [shredzillaAdminSecret], maxInstances: 5 },
  async (req, res) => {
    if (!verifyAdminBearer(req.headers.authorization, shredzillaAdminSecret.value())) {
      res.status(401).json({ error: "unauthorized" });
      return;
    }

    if (req.method === "GET") {
      const [subSnap, catSnap, repSnap] = await Promise.all([
        db.collection("exerciseSubmissions").orderBy("createdAt", "desc").limit(100).get(),
        db.collection("catalog").doc("community_exercises").get(),
        db.collection("contentReports").orderBy("createdAt", "desc").limit(50).get(),
      ]);
      const submissions = subSnap.docs.map((doc) => {
        const d = doc.data() || {};
        return {
          id: doc.id,
          name: d.name || "",
          approvedName: d.approvedName || null,
          muscle: d.muscle || "",
          loadMode: d.loadMode || "weight",
          locale: d.locale || "",
          uid: d.uid || "",
          contributorName: d.addedBy ?? d.contributorName ?? "",
          adminNote: d.adminNote || "",
          adminNoteAt: d.adminNoteAt?.toMillis?.() ?? null,
          status: d.status || "pending",
          names: d.names || {},
          createdAt: d.createdAt?.toMillis?.() ?? null,
          rewardedAt: d.rewardedAt?.toMillis?.() ?? null,
        };
      });
      const catalog = catSnap.exists ? (catSnap.data()?.exercises || []) : [];
      const reports = repSnap.docs.map((doc) => {
        const d = doc.data() || {};
        return {
          id: doc.id,
          targetType: d.targetType || "split",
          targetId: d.targetId || "",
          reason: d.reason || "",
          reporterUid: d.reporterUid || "",
          status: d.status || "open",
          createdAt: d.createdAt?.toMillis?.() ?? null,
        };
      });
      res.status(200).json({ submissions, catalog, reports });
      return;
    }

    if (req.method !== "POST") {
      res.status(405).json({ error: "method_not_allowed" });
      return;
    }

    const body = req.body || {};
    const action = String(body.action || "");
    const reviewedBy = String(body.reviewedBy || "admin").slice(0, 120);

    if (action === "approve_submission") {
      const submissionId = String(body.submissionId || "").trim();
      const approvedName = String(body.approvedName || "").trim();
      const muscle = String(body.muscle || "").trim();
      const loadMode = VALID_LOAD_MODES.has(body.loadMode) ? body.loadMode : "weight";
      if (!submissionId || approvedName.length < 2 || approvedName.length > 80 || !VALID_MUSCLES.has(muscle)) {
        res.status(400).json({ error: "invalid_submission_fields" });
        return;
      }
      if (!hasLatinLetters(approvedName)) {
        res.status(400).json({ error: "english_name_required" });
        return;
      }
      const names = {};
      if (body.names && typeof body.names === "object") {
        for (const [k, v] of Object.entries(body.names)) {
          const lang = String(k).trim().toLowerCase();
          const val = String(v || "").trim().slice(0, 80);
          if (["en", "ar", "de", "fr", "ru"].includes(lang) && val) names[lang] = val;
        }
      }
      const addedBy = sanitizeContributorName(body.addedBy || "");
      const subRef = db.collection("exerciseSubmissions").doc(submissionId);
      const existing = await subRef.get();
      if (!existing.exists) {
        res.status(404).json({ error: "submission_not_found" });
        return;
      }
      const now = Timestamp.now();
      const note = sanitizeAdminNote(body.note);
      const review = {
        status: "approved",
        approvedName,
        muscle,
        loadMode,
        names,
        // Always saved, empty too: the reviewer clearing it means nobody is credited
        ...(typeof body.addedBy === "string" ? { addedBy } : {}),
        ...(note ? { adminNote: note, adminNoteAt: now } : {}),
        reviewedBy,
        reviewedAt: now,
      };
      const pub = await publishAndRewardApprovedSubmission(subRef, { ...existing.data(), ...review }, review);
      if (!pub.published) {
        res.status(422).json({ error: pub.reason });
        return;
      }
      logger.info("admin approved submission", { submissionId, reviewedBy, ...pub });
      res.status(200).json({ ok: true, submissionId, status: "approved", ...pub });
      return;
    }

    if (action === "reject_submission") {
      const submissionId = String(body.submissionId || "").trim();
      if (!submissionId) {
        res.status(400).json({ error: "missing_submission_id" });
        return;
      }
      const subRef = db.collection("exerciseSubmissions").doc(submissionId);
      const existing = await subRef.get();
      if (!existing.exists) {
        res.status(404).json({ error: "submission_not_found" });
        return;
      }
      const now = Timestamp.now();
      const note = sanitizeAdminNote(body.note);
      await subRef.update({
        status: "rejected",
        ...(note ? { adminNote: note, adminNoteAt: now } : {}),
        reviewedBy,
        reviewedAt: now,
      });
      const pushSent = await sendNotePush(submissionId, existing.data(), note, now);
      res.status(200).json({ ok: true, submissionId, status: "rejected", pushSent });
      return;
    }

    // A note after the review: a thank-you, or something the reviewer remembered later
    if (action === "send_note") {
      const submissionId = String(body.submissionId || "").trim();
      const note = sanitizeAdminNote(body.note);
      if (!submissionId || !note) {
        res.status(400).json({ error: "missing_note" });
        return;
      }
      const subRef = db.collection("exerciseSubmissions").doc(submissionId);
      const existing = await subRef.get();
      if (!existing.exists) {
        res.status(404).json({ error: "submission_not_found" });
        return;
      }
      if (!["approved", "rejected"].includes(existing.data().status)) {
        res.status(409).json({ error: "review_it_first" });
        return;
      }
      const now = Timestamp.now();
      await subRef.update({ adminNote: note, adminNoteAt: now, noteBy: reviewedBy });
      const pushSent = await sendNotePush(submissionId, existing.data(), note, now);
      res.status(200).json({ ok: true, submissionId, pushSent });
      return;
    }

    if (action === "update_catalog_exercise") {
      const exerciseId = String(body.exerciseId || "").trim();
      const name = String(body.name || "").trim();
      const muscle = String(body.muscle || "").trim();
      const loadMode = VALID_LOAD_MODES.has(body.loadMode) ? body.loadMode : "weight";
      if (!exerciseId || name.length < 2 || name.length > 80 || !VALID_MUSCLES.has(muscle)) {
        res.status(400).json({ error: "invalid_catalog_fields" });
        return;
      }
      if (!hasLatinLetters(name)) {
        res.status(400).json({ error: "english_name_required" });
        return;
      }
      const names = {};
      if (body.names && typeof body.names === "object") {
        for (const [k, v] of Object.entries(body.names)) {
          const lang = String(k).trim().toLowerCase();
          const val = String(v || "").trim().slice(0, 80);
          if (["en", "ar", "de", "fr", "ru"].includes(lang) && val) names[lang] = val;
        }
      }
      const addedBy = sanitizeContributorName(body.addedBy || "");
      const catalogRef = db.collection("catalog").doc("community_exercises");
      const edit = await db.runTransaction(async (tx) => {
        const snap = await tx.get(catalogRef);
        const result = editCatalogExercise(snap.data()?.exercises, exerciseId, { name, muscle, loadMode, names, addedBy });
        if (result.list) tx.set(catalogRef, { exercises: result.list, updatedAt: Timestamp.now() }, { merge: true });
        return result;
      });
      if (edit.error) {
        res.status(edit.error === "exercise_not_found" ? 404 : 409).json({ error: edit.error });
        return;
      }
      logger.info("admin updated live catalog exercise", { exerciseId, reviewedBy, addedBy: addedBy || null });
      res.status(200).json({ ok: true, exerciseId, name, muscle, loadMode, addedBy: addedBy || null });
      return;
    }

    if (action === "delete_catalog_exercise") {
      const exerciseId = String(body.exerciseId || "").trim();
      if (!exerciseId) {
        res.status(400).json({ error: "missing_exercise_id" });
        return;
      }
      const catalogRef = db.collection("catalog").doc("community_exercises");
      await db.runTransaction(async (tx) => {
        const snap = await tx.get(catalogRef);
        const list = snap.exists ? (snap.data()?.exercises || []) : [];
        const filtered = list.filter((item) => item && item.id !== exerciseId);
        tx.set(catalogRef, { exercises: filtered, updatedAt: Timestamp.now() }, { merge: true });
      });
      res.status(200).json({ ok: true, exerciseId });
      return;
    }

    if (action === "delete_shared_split") {
      const code = normalizeSplitCode(body.code);
      if (!code) {
        res.status(400).json({ error: "invalid_code" });
        return;
      }
      await db.collection("sharedSplits").doc(code).delete();
      const reportId = String(body.reportId || "").trim();
      if (reportId) {
        await db.collection("contentReports").doc(reportId).set({
          status: "removed",
          reviewedBy,
          reviewedAt: Timestamp.now(),
        }, { merge: true });
      }
      res.status(200).json({ ok: true, code });
      return;
    }

    if (action === "dismiss_report") {
      const reportId = String(body.reportId || "").trim();
      if (!reportId) {
        res.status(400).json({ error: "missing_report_id" });
        return;
      }
      await db.collection("contentReports").doc(reportId).set({
        status: "dismissed",
        reviewedBy,
        reviewedAt: Timestamp.now(),
      }, { merge: true });
      res.status(200).json({ ok: true, reportId });
      return;
    }

    res.status(400).json({ error: "unknown_action" });
  },
);

