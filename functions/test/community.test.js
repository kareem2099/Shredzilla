const test = require("node:test");
const assert = require("node:assert/strict");
const {
  CONTRIBUTOR_PRO_HOURS,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  buildSubmissionEmail,
  buildContentReportEmail,
  normalizeSplitCode,
  sanitizePublicSplit,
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

test("emails format submission and content report cleanly", () => {
  const subEmail = buildSubmissionEmail("sub1", { name: "Pendulum Squat", muscle: "Legs", loadMode: "plates", uid: "u1" });
  assert.match(subEmail.subject, /Pendulum Squat/);
  assert.match(subEmail.text, /exerciseSubmissions\/sub1/);

  const repEmail = buildContentReportEmail("rep1", { targetType: "split", targetId: "A7K9M2", reason: "Spam", reporterUid: "u2" });
  assert.match(repEmail.subject, /A7K9M2/);
  assert.match(repEmail.text, /sharedSplits\/A7K9M2/);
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
