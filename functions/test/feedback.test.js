const test = require("node:test");
const assert = require("node:assert/strict");
const { SUPPORT_EMAIL, buildFeedbackEmail, sendViaResend } = require("../feedback");

test("buildFeedbackEmail formats subject, metadata, replyTo, and escapes HTML", () => {
  const email = buildFeedbackEmail("abc123", {
    uid: "user_99",
    category: "bug",
    message: "Crash on <RestPause> & 'timer'",
    userEmail: "lifter@example.com",
    appVersion: "1.7.2",
    versionCode: 42,
    device: "Realme RMX1971",
    androidSdk: 30,
    language: "ar",
  });

  assert.equal(email.to, SUPPORT_EMAIL);
  assert.equal(email.replyTo, "lifter@example.com");
  assert.equal(email.subject, "[DotShredzilla 1.7.2] [BUG] New feedback");
  assert.match(email.text, /feedback\/abc123/);
  assert.match(email.text, /Realme RMX1971/);
  assert.match(email.html, /&lt;RestPause&gt; &amp; &#39;timer&#39;/);
});

test("sendViaResend posts expected JSON payload with reply_to", async () => {
  let capturedUrl = null;
  let capturedOpts = null;
  const fakeFetch = async (url, opts) => {
    capturedUrl = url;
    capturedOpts = opts;
    return { ok: true, json: async () => ({ id: "re_123" }) };
  };

  const email = buildFeedbackEmail("doc1", {
    uid: "u1",
    category: "feature",
    message: "Add plate math",
    userEmail: "user@test.com",
  });
  const res = await sendViaResend({ apiKey: "re_secret", email, fetchImpl: fakeFetch });

  assert.equal(res.id, "re_123");
  assert.equal(capturedUrl, "https://api.resend.com/emails");
  assert.equal(capturedOpts.headers.Authorization, "Bearer re_secret");
  const body = JSON.parse(capturedOpts.body);
  assert.deepEqual(body.to, [SUPPORT_EMAIL]);
  assert.equal(body.reply_to, "user@test.com");
});
