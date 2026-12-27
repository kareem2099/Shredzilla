const CONTRIBUTOR_PRO_HOURS = 6;
const HOUR_MS = 60 * 60 * 1000;

const VALID_MUSCLES = new Set([
  "Legs", "Chest", "Back", "Shoulders", "Biceps", "Triceps", "Forearms", "Core",
]);

const VALID_LOAD_MODES = new Set(["weight", "plates", "bodyweight", "per_side"]);

function normalizeExerciseId(name) {
  return String(name || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "");
}

/** Extends Pro time by 6 hours from max(now, currentUntilMillis) as a Contributor reward. */
function grantContributorProHours(currentUntilMillis, nowMillis) {
  const base = Math.max(Number(currentUntilMillis) || 0, Number(nowMillis) || 0);
  return base + CONTRIBUTOR_PRO_HOURS * HOUR_MS;
}

/** Builds a clean community catalog entry from an approved exerciseSubmissions doc, or null if invalid. */
function buildCatalogExerciseEntry(data) {
  if (!data) return null;
  const name = String(data.approvedName || data.name || "").trim();
  if (name.length < 2 || name.length > 80) return null;
  const muscle = String(data.muscle || "").trim();
  if (!VALID_MUSCLES.has(muscle)) return null;
  const loadMode = VALID_LOAD_MODES.has(data.loadMode) ? data.loadMode : "weight";
  const id = String(data.normalizedId || "").trim() || normalizeExerciseId(name);
  if (!id) return null;
  const names = {};
  if (data.names && typeof data.names === "object") {
    for (const [k, v] of Object.entries(data.names)) {
      const lang = String(k).trim().toLowerCase();
      const label = String(v || "").trim();
      if (lang && label) names[lang] = label;
    }
  }
  return { id, name, muscle, loadMode, names };
}

/** Merges [entry] into [existing] by canonical id (updating in place if already present). */
function mergeCatalogExercises(existing, entry) {
  const list = Array.isArray(existing) ? existing.slice() : [];
  const idx = list.findIndex((item) => item && item.id === entry.id);
  if (idx >= 0) {
    list[idx] = { ...list[idx], ...entry, names: { ...(list[idx].names || {}), ...(entry.names || {}) } };
  } else {
    list.push(entry);
  }
  return list;
}

function buildSubmissionEmail(submissionId, data) {
  const name = String(data?.name || "Unnamed");
  const muscle = String(data?.muscle || "Unknown");
  const loadMode = String(data?.loadMode || "weight");
  const locale = String(data?.locale || "unknown");
  const uid = String(data?.uid || "unknown");
  return {
    to: ["support@dotsuite.dev"],
    subject: `[DotShredzilla Community] New exercise suggestion: ${name} (${muscle})`,
    text: [
      `New community exercise suggestion received!`,
      ``,
      `Submission ID: ${submissionId}`,
      `Exercise: ${name}`,
      `Muscle: ${muscle}`,
      `Load mode: ${loadMode}`,
      `Locale: ${locale}`,
      `User UID: ${uid}`,
      ``,
      `To approve: set status = "approved" on exerciseSubmissions/${submissionId} in Firestore.`,
      `Approving automatically publishes it to catalog/community_exercises and awards Contributor badge + 6h Pro.`,
    ].join("\n"),
  };
}

function buildContentReportEmail(reportId, data) {
  const targetType = String(data?.targetType || "split");
  const targetId = String(data?.targetId || "unknown");
  const reason = String(data?.reason || "No reason given");
  const reporterUid = String(data?.reporterUid || "unknown");
  return {
    to: ["support@dotsuite.dev"],
    subject: `[DotShredzilla UGC Report] ${targetType}: ${targetId}`,
    text: [
      `User-generated content report received:`,
      ``,
      `Report ID: ${reportId}`,
      `Target: ${targetType} / ${targetId}`,
      `Reason: ${reason}`,
      `Reporter UID: ${reporterUid}`,
      ``,
      `Review in Firestore (sharedSplits/${targetId}) and delete if abusive.`,
    ].join("\n"),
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
      id: String(e.id || normalizeExerciseId(e.name)),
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
  CONTRIBUTOR_PRO_HOURS,
  VALID_MUSCLES,
  VALID_LOAD_MODES,
  normalizeExerciseId,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  buildSubmissionEmail,
  buildContentReportEmail,
  normalizeSplitCode,
  sanitizePublicSplit,
};
