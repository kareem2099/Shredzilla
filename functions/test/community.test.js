const test = require("node:test");
const assert = require("node:assert/strict");
const { sendViaResend } = require("../feedback");
const {
  CONTRIBUTOR_PRO_HOURS,
  sanitizeContributorName,
  grantContributorProHours,
  buildCatalogExerciseEntry,
  mergeCatalogExercises,
  editCatalogExercise,
  withoutContributor,
  hasLatinLetters,
  normalizeExerciseId,
  sanitizeAdminNote,
  buildApprovalPushMessage,
  buildNotePushMessage,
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

  const exEmail = buildContentReportEmail("rep2", { targetType: "exercise", targetId: "belt_squat", reason: "Wrong name or muscle", reporterUid: "u2" });
  assert.match(exEmail.text, /Live Community Catalog \(belt_squat\)/);
  assert.doesNotMatch(exEmail.text, /sharedSplits/);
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

  // Nobody is credited unless they asked for it, and a reviewer can always take the name off
  const base = { name: "Pendulum Squat", muscle: "Legs", loadMode: "plates" };
  assert.equal("addedBy" in buildCatalogExerciseEntry(base), false);
  assert.equal("addedBy" in buildCatalogExerciseEntry({ ...base, contributorName: "Kareem", addedBy: "" }), false);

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

test("exercise ids are the ones the app looks up", () => {
  // The same names and ids are checked against exerciseIdOf() in CommunityAndSharingTest.kt
  for (const [name, id] of [
    ["Pendulum Squat", "pendulum_squat"],
    ["T-Bar Row Machine", "t-bar_row_machine"],
    ["Hip Thrust (Smith)", "hip_thrust_(smith)"],
    ["Push/Pull Sled", "push_pull_sled"],
    ["سكوات البندول", "سكوات_البندول"],
    ["..", "x.."],
    ["__a__", "x__a__"],
  ]) assert.equal(normalizeExerciseId(name), id);
  const arabic = buildCatalogExerciseEntry({ name: "سكوات البندول", muscle: "Legs" });
  assert.equal(arabic.id, "سكوات_البندول");
  assert.equal(hasLatinLetters("سكوات البندول"), false);
  assert.equal(hasLatinLetters("Pendulum Squat"), true);
});

test("renaming a catalog exercise keeps its old ids and refuses a name that's taken", () => {
  const list = [
    { id: "belt_squat_machine", name: "Belt Squat Machine", muscle: "Legs", loadMode: "plates", names: {}, addedBy: "Kareem" },
    { id: "t_bar_row", name: "T-Bar Row Machine", muscle: "Back", loadMode: "plates", names: {} },
  ];
  const fields = { muscle: "Legs", loadMode: "plates", names: { en: "Belt Squat" }, addedBy: "" };
  const once = editCatalogExercise(list, "belt_squat_machine", { ...fields, name: "Belt Squat" }).list;
  assert.equal(once[0].id, "belt_squat");
  assert.deepEqual(once[0].formerIds, ["belt_squat_machine"]);
  assert.equal("addedBy" in once[0], false);
  const twice = editCatalogExercise(once, "belt_squat", { ...fields, name: "Hip Belt Squat" }).list;
  assert.deepEqual(twice[0].formerIds, ["belt_squat_machine", "belt_squat"]);
  const back = editCatalogExercise(twice, "hip_belt_squat", { ...fields, name: "Belt Squat" }).list;
  assert.deepEqual(back[0].formerIds, ["belt_squat_machine", "hip_belt_squat"]);

  assert.equal(editCatalogExercise(list, "nope", { ...fields, name: "X Y" }).error, "exercise_not_found");
  assert.equal(editCatalogExercise(list, "belt_squat_machine", { ...fields, name: "T-Bar Row Machine" }).error, "name_already_exists");

  // An entry saved with the old kind of id is found by name, not added twice
  const merged = mergeCatalogExercises(list, { id: "t-bar_row_machine", name: "T-Bar Row Machine", muscle: "Back", loadMode: "plates", names: {} });
  assert.equal(merged.length, 2);
  assert.deepEqual(merged[1].formerIds, ["t_bar_row"]);
});

test("a deleted account's name leaves the catalog, its exercises stay", () => {
  const list = [
    { id: "belt_squat", formerIds: ["belt_squat_machine"], name: "Belt Squat", addedBy: "Kareem" },
    { id: "ring_dip", name: "Ring Dip", addedBy: "Sam" },
  ];
  const cleaned = withoutContributor(list, ["belt_squat_machine"]);
  assert.equal(cleaned.length, 2);
  assert.equal("addedBy" in cleaned[0], false);
  assert.equal(cleaned[1].addedBy, "Sam");
});

test("reviewer notes are plain, short text and reach the push", () => {
  assert.equal(sanitizeAdminNote("  شكرًا!\r\n\r\n\r\n\r\nعدّلت الاسم\u0007 "), "شكرًا!\n\nعدّلت الاسم");
  assert.equal(Array.from(sanitizeAdminNote("💪".repeat(500))).length, 400);
  assert.equal(sanitizeAdminNote({ a: 1 }), "");
  assert.equal(sanitizeAdminNote("   "), "");

  const plain = buildApprovalPushMessage({ name: "Belt Squat", locale: "en" });
  const withNote = buildApprovalPushMessage({ name: "Belt Squat", locale: "en", note: "Fixed the spelling, thanks!" });
  assert.equal(withNote.title, plain.title);
  assert.ok(withNote.body.startsWith(plain.body) && withNote.body.endsWith("Fixed the spelling, thanks!"));

  for (const locale of ["en", "ar-EG", "de", "fr", "ru", "xx"]) {
    const msg = buildNotePushMessage({ name: "Belt Squat", names: { ar: "سكوات بالحزام" }, locale, note: "Hello" });
    assert.ok(msg.title.includes(locale.startsWith("ar") ? "سكوات بالحزام" : "Belt Squat"));
    assert.equal(msg.body, "Hello");
  }
});
