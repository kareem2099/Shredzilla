/**
 * Founding members: the first FOUNDING_LIMIT accounts to finish onboarding, numbered #1, #2… in
 * that order. Kept free of Firebase so it can be unit tested.
 */
const FOUNDING_LIMIT = 100;

/** Onboarding's last step saves this field; until then the account isn't really in the app. */
const ONBOARDING_DONE_FIELD = "weeklyGoalFrequency";

/**
 * True for the profile write that finished onboarding: the last step's answer appears for the
 * first time. Changing the weekly goal later in Settings doesn't count again.
 * @param {object|undefined} before profile data before the write (undefined when it didn't exist)
 * @param {object|undefined} after profile data after the write (undefined when it was deleted)
 */
function finishedOnboarding(before, after) {
  const done = (data) => data != null && data[ONBOARDING_DONE_FIELD] != null;
  return done(after) && !done(before);
}

module.exports = { finishedOnboarding, FOUNDING_LIMIT, ONBOARDING_DONE_FIELD };
