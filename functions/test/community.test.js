const test = require("node:test");
const assert = require("node:assert/strict");
const { sendViaResend } = require("../feedback");
const {
  CONTRIBUTOR_PRO_HOURS,
  sanitizeContributorName,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  buildApprovalPushMessage,
  buildSubmissionEmail,
  buildContentReportEmail,
  normalizeSplitCode,
  sanitizePublicSplit,
  verifyAdminBearer,
} = require("../community");

test("grantContributorProHours adds 6 hours from now when no active Pro time", () => {
  const now = 1_700_000_000_000;
  const next = grantContributorProHours(0, now);
  assert.equal(next, now + CONTRIBUTOR_PRO_HOURS * 3600 * 1000);
});

test("grantContributorProHours stacks 6 hours on top of active Pro time", () => {
  const now = 1_700_000_000_000;
  const existing = now + 2 * 3600 * 1000;
  const next = grantContributorProHours(existing, now);
  assert.equal(next, existing + 6 * 3600 * 1000);
});

test("buildCatalogExerciseEntry validates muscle and normalizes id", () => {
  const entry = buildCatalogExerciseEntry({
    name: "  Pendulum Squat ",
    muscle: "Legs",
    loadMode: "plates",
    names: { ar: "سكوات البندول", de: "Pendel-Kniebeuge" },
  });
  assert.deepEqual(entry, {
    id: "pendulum_squat",
    name: "Pendulum Squat",
    muscle: "Legs",
    loadMode: "plates",
    names: { ar: "سكوات البندول", de: "Pendel-Kniebeuge" },
  });
  assert.equal(buildCatalogExerciseEntry({ name: "X", muscle: "Legs" }), null);
  assert.equal(buildCatalogExerciseEntry({ name: "Good Lift", muscle: "InvalidMuscle" }), null);
});

test("mergeCatalogExercises deduplicates by id and merges localized names", () => {
  const initial = [{ id: "pendulum_squat", name: "Pendulum Squat", muscle: "Legs", loadMode: "plates", names: { ar: "سكوات البندول" } }];
  const updated = mergeCatalogExercises(initial, {
    id: "pendulum_squat",
    name: "Pendulum Squat",
    muscle: "Legs",
    loadMode: "plates",
    names: { fr: "Squat pendulaire" },
  });
  assert.equal(updated.length, 1);
  assert.deepEqual(updated[0].names, { ar: "سكوات البندول", fr: "Squat pendulaire" });

  const withSecond = mergeCatalogExercises(updated, {
    id: "bayesian_curl",
    name: "Bayesian Curl",
    muscle: "Biceps",
    loadMode: "weight",
    names: {},
  });
  assert.equal(withSecond.length, 2);
});

test("emails format submission and content report cleanly and work with sendViaResend", async () => {
  const subEmail = buildSubmissionEmail("sub1", { name: "Pendulum Squat", muscle: "Legs", loadMode: "plates", uid: "u1" });
  assert.equal(subEmail.to, "support@dotsuite.dev");
  assert.match(subEmail.subject, /Pendulum Squat/);
  assert.match(subEmail.text, /dotsuite\.dev\/dashboard\/admin\/shredzilla/);
  assert.match(subEmail.html, /Pendulum Squat/);

  let capturedBody = null;
  await sendViaResend({
    apiKey: "re_test",
    email: subEmail,
    fetchImpl: async (_url, opts) => {
      capturedBody = JSON.parse(opts.body);
      return { ok: true, json: async () => ({ id: "em_123" }) };
    },
  });
  assert.deepEqual(capturedBody.to, ["support@dotsuite.dev"]);

  const repEmail = buildContentReportEmail("rep1", { targetType: "split", targetId: "A7K9M2", reason: "Spam", reporterUid: "u2" });
  assert.equal(repEmail.to, "support@dotsuite.dev");
  assert.match(repEmail.subject, /A7K9M2/);
  assert.match(repEmail.text, /sharedSplits\/A7K9M2/);
  assert.match(repEmail.html, /A7K9M2/);
});

test("normalizeSplitCode and sanitizePublicSplit strip creatorUid cleanly", () => {
  assert.equal(normalizeSplitCode(" a7k-9m2 "), "A7K9M2");
  assert.equal(normalizeSplitCode("O0I1AB"), null);
  const pub = sanitizePublicSplit("A7K9M2", {
    title: "Push Day",
    creatorUid: "secret-uid-123",
    creatorName: "Kareem",
    targetSetsMin: 3,
    targetSetsMax: 4,
    importCount: 7,
    exercises: [{ id: "bench_press", name: "Bench Press", muscle: "Chest" }],
  });
  assert.equal(pub.code, "A7K9M2");
  assert.equal(pub.creatorName, "Kareem");
  assert.equal("creatorUid" in pub, false);
  assert.equal(pub.exercises.length, 1);
});

test("verifyAdminBearer uses constant-time comparison and rejects invalid headers", () => {
  assert.equal(verifyAdminBearer("Bearer super-secret-token", "super-secret-token"), true);
  assert.equal(verifyAdminBearer("Bearer wrong-secret-token", "super-secret-token"), false);
  assert.equal(verifyAdminBearer("Basic super-secret-token", "super-secret-token"), false);
  assert.equal(verifyAdminBearer("", "super-secret-token"), false);
  assert.equal(verifyAdminBearer("Bearer abc", ""), false);
});

test("sanitizeContributorName and addedBy attribution work cleanly", () => {
  assert.equal(sanitizeContributorName("  Kareem   Dev  "), "Kareem Dev");
  assert.equal(sanitizeContributorName("kareem@dotsuite.dev"), "kareem");
  assert.equal(sanitizeContributorName(""), "");

  const entry = buildCatalogExerciseEntry(
    { name: "Pendulum Squat", muscle: "Legs", loadMode: "plates", contributorName: "Kareem" },
    "Fallback",
  );
  assert.equal(entry.addedBy, "Kareem");

  const fromFallback = buildCatalogExerciseEntry(
    { name: "Pendulum Squat", muscle: "Legs", loadMode: "plates" },
    "Kareem",
  );
  assert.equal(fromFallback.addedBy, "Kareem");

  const merged = mergeCatalogExercises([entry], {
    id: "pendulum_squat",
    name: "Pendulum Squat",
    muscle: "Legs",
    loadMode: "plates",
    names: { ar: "سكوات البندول" },
  });
  assert.equal(merged[0].addedBy, "Kareem");
});

test("buildApprovalPushMessage localizes across all 5 languages", () => {
  const names = {
    en: "Pendulum Squat",
    ar: "سكوات البندول",
    de: "Pendulum-Kniebeuge",
    fr: "Squat pendulaire",
    ru: "Маятниковые приседания",
  };
  const ar = buildApprovalPushMessage({ name: "Pendulum Squat", names, locale: "ar-EG" });
  assert.match(ar.title, /قبول/);
  assert.match(ar.body, /سكوات البندول/);
  assert.match(ar.body, /6/);

  for (const [loc, expected] of [["en", "Pendulum Squat"], ["de", "Pendulum-Kniebeuge"], ["fr", "Squat pendulaire"], ["ru", "Маятниковые приседания"]]) {
    const msg = buildApprovalPushMessage({ name: "Pendulum Squat", names, locale: loc });
    assert.ok(msg.title.length > 5);
    assert.ok(msg.body.includes(expected));
  }
});
