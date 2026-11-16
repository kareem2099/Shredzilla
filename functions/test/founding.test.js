const test = require("node:test");
const assert = require("node:assert");
const { finishedOnboarding } = require("../founding");

const done = { gender: "Male", weeklyGoalFrequency: "3 times per week" };

test("the write that saves the last onboarding step counts", () => {
  assert.equal(finishedOnboarding({ gender: "Male" }, done), true);
  assert.equal(finishedOnboarding(undefined, done), true);
});

test("earlier steps and sign-in writes don't count", () => {
  assert.equal(finishedOnboarding(undefined, { uid: "a", email: "a@x" }), false);
  assert.equal(finishedOnboarding({ uid: "a" }, { uid: "a", gender: "Female", age: 30 }), false);
});

test("later profile writes and goal changes don't count again", () => {
  assert.equal(finishedOnboarding(done, { ...done, stats: { sets: 1 } }), false);
  assert.equal(finishedOnboarding(done, { ...done, weeklyGoalFrequency: "Every day" }), false);
});

test("a deleted profile doesn't count", () => {
  assert.equal(finishedOnboarding(done, undefined), false);
});
