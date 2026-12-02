/**
 * Formats in-app feedback submissions into an email notification for support@dotsuite.dev
 * and sends them via Resend's HTTP API (using Node 22's built-in fetch).
 * Kept free of Firebase Admin so it can be unit tested directly.
 */
const SUPPORT_EMAIL = "support@dotsuite.dev";
const DEFAULT_FROM_EMAIL = "DotShredzilla <support@dotsuite.dev>";
const RESEND_ENDPOINT = "https://api.resend.com/emails";

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function buildFeedbackEmail(feedbackId, data = {}) {
  const category = String(data.category || "feedback").toUpperCase();
  const appVersion = data.appVersion || "unknown";
  const versionCode = data.versionCode != null ? ` (${data.versionCode})` : "";
  const userEmail = typeof data.userEmail === "string" && data.userEmail.includes("@") ? data.userEmail.trim() : null;
  const uid = data.uid || "unknown";
  const device = data.device || "unknown";
  const androidSdk = data.androidSdk != null ? `SDK ${data.androidSdk}` : "unknown";
  const language = data.language || "unknown";
  const message = String(data.message || "").trim();

  const subject = `[DotShredzilla ${appVersion}] [${category}] New feedback`;
  const text = [
    `Category: ${category}`,
    `From: ${userEmail || "No email"} (uid: ${uid})`,
    `App: DotShredzilla ${appVersion}${versionCode}`,
    `Device: ${device} · Android ${androidSdk}`,
    `Language: ${language}`,
    `Document: feedback/${feedbackId}`,
    "",
    "Message:",
    message,
  ].join("\n");

  const html = `
    <div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;max-width:600px;color:#111;">
      <h2 style="margin:0 0 12px;">[${escapeHtml(category)}] DotShredzilla Feedback</h2>
      <div style="background:#f5f7f6;border-radius:10px;padding:14px 16px;margin-bottom:16px;white-space:pre-wrap;line-height:1.5;">${escapeHtml(message)}</div>
      <table style="border-collapse:collapse;font-size:13px;color:#444;">
        <tr><td style="padding:3px 12px 3px 0;"><strong>User email</strong></td><td>${escapeHtml(userEmail || "—")}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>User UID</strong></td><td><code>${escapeHtml(uid)}</code></td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>App version</strong></td><td>${escapeHtml(appVersion)}${escapeHtml(versionCode)}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>Device</strong></td><td>${escapeHtml(device)} · Android ${escapeHtml(androidSdk)}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>Language</strong></td><td>${escapeHtml(language)}</td></tr>
        <tr><td style="padding:3px 12px 3px 0;"><strong>Firestore</strong></td><td><code>feedback/${escapeHtml(feedbackId)}</code></td></tr>
      </table>
    </div>
  `.trim();

  return {
    to: SUPPORT_EMAIL,
    replyTo: userEmail,
    subject,
    text,
    html,
  };
}

async function sendViaResend({ apiKey, from = DEFAULT_FROM_EMAIL, email, fetchImpl = fetch }) {
  if (!apiKey) {
    throw new Error("Missing RESEND_API_KEY");
  }
  const payload = {
    from,
    to: [email.to],
    subject: email.subject,
    text: email.text,
    html: email.html,
  };
  if (email.replyTo) {
    payload.reply_to = email.replyTo;
  }

  const res = await fetchImpl(RESEND_ENDPOINT, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  });
  if (!res.ok) {
    const body = await res.text().catch(() => "");
    throw new Error(`Resend API error ${res.status}: ${body}`);
  }
  return res.json();
}

module.exports = {
  SUPPORT_EMAIL,
  DEFAULT_FROM_EMAIL,
  buildFeedbackEmail,
  sendViaResend,
};
