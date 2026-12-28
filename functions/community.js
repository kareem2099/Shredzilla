const { timingSafeEqual } = require("crypto");
const { SUPPORT_EMAIL } = require("./feedback");

const ADMIN_PANEL_URL = "https://dotsuite.dev/dashboard/admin/shredzilla";

function verifyAdminBearer(authHeader, expectedSecret) {
  if (typeof authHeader !== "string" || typeof expectedSecret !== "string" || !expectedSecret) return false;
  if (!authHeader.startsWith("Bearer ")) return false;
  const provided = Buffer.from(authHeader.slice("Bearer ".length).trim(), "utf8");
  const expected = Buffer.from(expectedSecret.trim(), "utf8");
  if (provided.length !== expected.length || provided.length === 0) return false;
  return timingSafeEqual(provided, expected);
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

const CONTRIBUTOR_PRO_HOURS = 6;
const HOUR_MS = 60 * 60 * 1000;

const VALID_MUSCLES = new Set([
  "Legs", "Chest", "Back", "Shoulders", "Biceps", "Triceps", "Forearms", "Core",
]);

const VALID_LOAD_MODES = new Set(["weight", "plates", "bodyweight", "per_side"]);

function sanitizeContributorName(raw) {
  let clean = String(raw || "").trim().replace(/\s+/g, " ");
  if (!clean) return "";
  if (clean.includes("@")) {
    clean = clean.split("@")[0].trim();
  }
  return clean.slice(0, 40);
}

/**
 * The id the app uses for an exercise name. Must stay the same as exerciseIdOf() in
 * ExerciseModels.kt, or the app can't match a catalog entry with what people log.
 */
function normalizeExerciseId(name) {
  const id = String(name || "").trim().toLowerCase().replace(/ /g, "_").replace(/\//g, "_");
  if (!id) return "";
  return id === "." || id === ".." || (id.startsWith("__") && id.endsWith("__")) ? `x${id}` : id;
}

/** The catalog's main name is shown in every language without its own, so it has to be readable in all of them. */
function hasLatinLetters(name) {
  return (String(name || "").match(/[a-z]/gi) || []).length >= 2;
}

const MAX_NOTE_LENGTH = 400;

/** The reviewer's note as plain text: no control characters, at most one empty line in a row, 400 characters. */
function sanitizeAdminNote(raw) {
  if (typeof raw !== "string") return "";
  const clean = raw
    .replace(/\r\n?/g, "\n")
    .replace(/[\u0000-\u0009\u000B-\u001F\u007F]/g, " ")
    .replace(/[ ]+\n/g, "\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
  return Array.from(clean).slice(0, MAX_NOTE_LENGTH).join("").trim();
}

/** Extends Pro time by 6 hours from max(now, currentUntilMillis) as a Contributor reward. */
function grantContributorProHours(currentUntilMillis, nowMillis) {
  const base = Math.max(Number(currentUntilMillis) || 0, Number(nowMillis) || 0);
  return base + CONTRIBUTOR_PRO_HOURS * HOUR_MS;
}

/**
 * Builds a clean community catalog entry from an approved exerciseSubmissions doc, or null if invalid.
 * A name is credited only if the contributor asked for it (contributorName) and the reviewer didn't
 * clear it (addedBy: ""); the account's name is never used on its own.
 */
function buildCatalogExerciseEntry(data) {
  if (!data) return null;
  const approvedName = String(data.approvedName || "").trim();
  const name = approvedName || String(data.name || "").trim();
  if (name.length < 2 || name.length > 80) return null;
  const muscle = String(data.muscle || "").trim();
  if (!VALID_MUSCLES.has(muscle)) return null;
  const loadMode = VALID_LOAD_MODES.has(data.loadMode) ? data.loadMode : "weight";
  const id = normalizeExerciseId(name);
  if (!id) return null;
  const names = {};
  if (data.names && typeof data.names === "object") {
    for (const [k, v] of Object.entries(data.names)) {
      const lang = String(k).trim().toLowerCase();
      const label = String(v || "").trim();
      if (lang && label) names[lang] = label;
    }
  }
  const addedBy = sanitizeContributorName(typeof data.addedBy === "string" ? data.addedBy : data.contributorName);
  return addedBy ? { id, name, muscle, loadMode, names, addedBy } : { id, name, muscle, loadMode, names };
}

/** Every id a catalog item is or was known by, so a rename never cuts it off from logged sets. */
function withFormerIds(item, ...ids) {
  const formerIds = [...new Set([...(Array.isArray(item.formerIds) ? item.formerIds : []), ...ids])]
    .filter((id) => typeof id === "string" && id && id !== item.id);
  const { formerIds: _old, ...rest } = item;
  return formerIds.length > 0 ? { ...rest, formerIds } : rest;
}

/** Whether [item] is the exercise with this id; older entries have an id that doesn't match their name. */
function isCatalogExercise(item, id) {
  return Boolean(item) && (item.id === id || normalizeExerciseId(item.name) === id);
}

/** Merges [entry] into [existing] by canonical id (updating in place if already present). */
function mergeCatalogExercises(existing, entry) {
  const list = Array.isArray(existing) ? existing.slice() : [];
  const idx = list.findIndex((item) => isCatalogExercise(item, entry.id));
  if (idx >= 0) {
    const merged = {
      ...list[idx],
      ...entry,
      names: { ...(list[idx].names || {}), ...(entry.names || {}) },
    };
    const addedBy = sanitizeContributorName(entry.addedBy || list[idx].addedBy || "");
    if (addedBy) merged.addedBy = addedBy;
    list[idx] = withFormerIds(merged, list[idx].id);
  } else {
    list.push(entry);
  }
  return list;
}

/**
 * Replaces the catalog exercise [exerciseId] with the reviewer's edit. A new name gives it a new id,
 * the one the app looks for, and the old id is kept in formerIds.
 * Returns { list } or { error: "exercise_not_found" | "name_already_exists" }.
 */
function editCatalogExercise(existing, exerciseId, { name, muscle, loadMode, names, addedBy }) {
  const list = Array.isArray(existing) ? existing.slice() : [];
  const idx = list.findIndex((item) => item && item.id === exerciseId);
  if (idx < 0) return { error: "exercise_not_found" };
  const id = normalizeExerciseId(name);
  if (list.some((item, i) => i !== idx && isCatalogExercise(item, id))) return { error: "name_already_exists" };
  const next = { id, name, muscle, loadMode, names, formerIds: list[idx].formerIds };
  if (addedBy) next.addedBy = addedBy;
  list[idx] = withFormerIds(next, exerciseId);
  return { list };
}

/** Takes a deleted account's name off the exercises it contributed; the exercises stay. */
function withoutContributor(existing, publishedIds) {
  const ids = new Set(publishedIds);
  return (Array.isArray(existing) ? existing : []).map((item) => {
    if (!item || !item.addedBy || !(ids.has(item.id) || (item.formerIds || []).some((id) => ids.has(id)))) return item;
    const { addedBy: _name, ...rest } = item;
    return rest;
  });
}

/** Localized FCM notification copy sent to a contributor when their suggested exercise is approved. */
function buildApprovalPushMessage({ name, names = {}, locale = "en", note = "" }) {
  const message = approvalPushCopy({ name, names, locale });
  const clean = sanitizeAdminNote(note);
  return clean ? { ...message, body: `${message.body}\n\n💬 ${clean}` } : message;
}

const NOTE_PUSH_TITLES = {
  en: (name) => `About your suggestion: ${name}`,
  ar: (name) => `بخصوص اقتراحك: ${name}`,
  de: (name) => `Zu deinem Vorschlag: ${name}`,
  fr: (name) => `À propos de votre suggestion : ${name}`,
  ru: (name) => `О вашем предложении: ${name}`,
};

/** Push for a note on its own: a suggestion that wasn't added, or a note sent after the review. */
function buildNotePushMessage({ name, names = {}, locale = "en", note }) {
  const lang = String(locale || "en").trim().toLowerCase().split(/[-_]/)[0];
  const title = NOTE_PUSH_TITLES[lang] || NOTE_PUSH_TITLES.en;
  return { title: title(String(names?.[lang] || name || "").trim()), body: sanitizeAdminNote(note) };
}

function approvalPushCopy({ name, names = {}, locale = "en" }) {
  const lang = String(locale || "en").trim().toLowerCase().split(/[-_]/)[0];
  const displayName = String(names?.[lang] || name || "").trim();
  switch (lang) {
    case "ar":
      return {
        title: "تم قبول تمرينك! 🎉",
        body: `شكرًا على مساعدتك! "${displayName}" بقى متاح للجميع دلوقتي — تفضل هديتك: شارة المساهم + 6 ساعات Pro مجانًا.`,
      };
    case "de":
      return {
        title: "Übung freigegeben! 🎉",
        body: `Danke für deine Hilfe! „${displayName}“ ist jetzt für alle live — dein Geschenk: Mitwirkender-Abzeichen + 6 Std. Pro gratis.`,
      };
    case "fr":
      return {
        title: "Exercice approuvé ! 🎉",
        body: `Merci pour ta contribution ! « ${displayName} » est en ligne pour tous — ton cadeau : badge Contributeur + 6 h Pro offertes.`,
      };
    case "ru":
      return {
        title: "Упражнение одобрено! 🎉",
        body: `Спасибо за помощь! «${displayName}» теперь доступно всем — твой подарок: значок участника + 6 ч. Pro бесплатно.`,
      };
    default:
      return {
        title: "Exercise approved! 🎉",
        body: `Thanks for helping build DotShredzilla! "${displayName}" is now live — enjoy your gift: Contributor badge + 6 free Pro hours.`,
      };
  }
}

function buildSubmissionEmail(submissionId, data) {
  const name = String(data?.name || "Unnamed");
  const muscle = String(data?.muscle || "Unknown");
  const loadMode = String(data?.loadMode || "weight");
  const locale = String(data?.locale || "unknown");
  const uid = String(data?.uid || "unknown");
  const text = [
    `New community exercise suggestion received!`,
    ``,
    `Submission ID: ${submissionId}`,
    `Exercise: ${name}`,
    `Muscle: ${muscle}`,
    `Load mode: ${loadMode}`,
    `Locale: ${locale}`,
    `User UID: ${uid}`,
    ``,
    `To approve or edit 5-language names: ${ADMIN_PANEL_URL}`,
    `Approving automatically publishes it to catalog/community_exercises and awards Contributor badge + 6h Pro.`,
  ].join("\n");
  const html = `
    <div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;max-width:600px;color:#111;">
      <h2 style="margin:0 0 12px;">New Community Exercise Suggestion</h2>
      <p style="font-size:16px;font-weight:700;margin:0 0 12px;">${escapeHtml(name)} (${escapeHtml(muscle)})</p>
      <table style="border-collapse:collapse;font-size:13px;color:#444;">
        <tr><td style="padding:3px 12px 3px 0;"><strong>Load mode</strong></td><td>${escapeHtml(loadMode)}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>Locale</strong></td><td>${escapeHtml(locale)}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>User UID</strong></td><td><code>${escapeHtml(uid)}</code></td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>Firestore</strong></td><td><code>exerciseSubmissions/${escapeHtml(submissionId)}</code></td></tr>
      </table>
      <p style="margin-top:16px;"><a href="${ADMIN_PANEL_URL}" style="display:inline-block;background:#10b981;color:#052e16;font-weight:700;padding:10px 18px;border-radius:10px;text-decoration:none;">Review &amp; Approve in DotSuite Admin</a></p>
    </div>
  `.trim();
  return {
    to: SUPPORT_EMAIL,
    subject: `[DotShredzilla Community] New exercise suggestion: ${name} (${muscle})`,
    text,
    html,
  };
}

function buildContentReportEmail(reportId, data) {
  const targetType = String(data?.targetType || "split");
  const targetId = String(data?.targetId || "unknown");
  const reason = String(data?.reason || "No reason given");
  const reporterUid = String(data?.reporterUid || "unknown");
  const next = targetType === "exercise"
    ? `Fix or remove it in the admin page, under Live Community Catalog (${targetId}).`
    : `Review in Firestore (sharedSplits/${targetId}) and delete if abusive.`;
  const text = [
    `User-generated content report received:`,
    ``,
    `Report ID: ${reportId}`,
    `Target: ${targetType} / ${targetId}`,
    `Reason: ${reason}`,
    `Reporter UID: ${reporterUid}`,
    ``,
    next,
  ].join("\n");
  const html = `
    <div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;max-width:600px;color:#111;">
      <h2 style="margin:0 0 12px;">UGC Content Report</h2>
      <p><strong>${escapeHtml(targetType)}</strong>: <code>${escapeHtml(targetId)}</code></p>
      <p><strong>Reason:</strong> ${escapeHtml(reason)}</p>
      <p><strong>Reporter UID:</strong> <code>${escapeHtml(reporterUid)}</code></p>
      <p>${escapeHtml(next)}</p>
      <p style="font-size:12px;color:#666;">Report doc: <code>contentReports/${escapeHtml(reportId)}</code></p>
    </div>
  `.trim();
  return {
    to: SUPPORT_EMAIL,
    subject: `[DotShredzilla UGC Report] ${targetType}: ${targetId}`,
    text,
    html,
  };
}

/** Extracts and validates a 6-character split code, stripping dashes/whitespace. */
function normalizeSplitCode(raw) {
  const clean = String(raw || "").trim().toUpperCase().replace(/[-\s]/g, "");
  return /^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}$/.test(clean) ? clean : null;
}

/** Strips private fields (like creatorUid) before serving a split preview to dotsuite.dev/split/{code}. */
function sanitizePublicSplit(code, data) {
  if (!data || typeof data.title !== "string" || !Array.isArray(data.exercises)) return null;
  const exercises = data.exercises
    .filter((e) => e && typeof e.name === "string" && e.name.trim().length > 0)
    .slice(0, 40)
    .map((e) => ({
      id: normalizeExerciseId(e.name),
      name: String(e.name).trim().slice(0, 80),
      muscle: VALID_MUSCLES.has(e.muscle) ? e.muscle : null,
    }));
  if (exercises.length === 0) return null;
  return {
    code,
    title: data.title.trim().slice(0, 80),
    exercises,
    targetSetsMin: Number.isInteger(data.targetSetsMin) ? data.targetSetsMin : null,
    targetSetsMax: Number.isInteger(data.targetSetsMax) ? data.targetSetsMax : null,
    creatorName: typeof data.creatorName === "string" && data.creatorName.trim() ? data.creatorName.trim().slice(0, 40) : null,
    importCount: Number.isInteger(data.importCount) ? data.importCount : 0,
  };
}

module.exports = {
  ADMIN_PANEL_URL,
  CONTRIBUTOR_PRO_HOURS,
  VALID_MUSCLES,
  VALID_LOAD_MODES,
  verifyAdminBearer,
  sanitizeContributorName,
  normalizeExerciseId,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  editCatalogExercise,
  withoutContributor,
  hasLatinLetters,
  sanitizeAdminNote,
  MAX_NOTE_LENGTH,
  buildApprovalPushMessage,
  buildNotePushMessage,
  buildSubmissionEmail,
  buildContentReportEmail,
  normalizeSplitCode,
  sanitizePublicSplit,
};
