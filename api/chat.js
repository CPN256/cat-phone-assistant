const WINDOW_MS = 10 * 60 * 1000;
const MAX_REQUESTS = 12;
const MAX_MESSAGE_CHARS = 2000;
const buckets = new Map();

function reply(res, status, body) {
  res.status(status).setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store");
  return res.json(body);
}

function clientKey(req) {
  const forwarded = req.headers["x-forwarded-for"];
  return (Array.isArray(forwarded) ? forwarded[0] : String(forwarded || "unknown").split(",")[0]).trim();
}

function extractText(data) {
  const candidateParts = data?.candidates?.[0]?.content?.parts;
  if (Array.isArray(candidateParts)) {
    return candidateParts.filter(part => typeof part?.text === "string").map(part => part.text).join("\n").trim();
  }
  if (typeof data?.output_text === "string" && data.output_text.trim()) return data.output_text.trim();
  const steps = Array.isArray(data?.steps) ? data.steps : [];
  return steps.filter(step => step.type === "model_output" && Array.isArray(step.content))
    .flatMap(step => step.content).filter(part => part.type === "text" && typeof part.text === "string")
    .map(part => part.text).join("\n").trim();
}

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return reply(res, 405, { error: "Use POST for CAT AI requests." });
  }

  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) return reply(res, 503, { error: "CAT's online brain has not been configured yet." });

  const message = typeof req.body?.message === "string" ? req.body.message.trim() : "";
  if (!message) return reply(res, 400, { error: "Please send a message for CAT." });
  if (message.length > MAX_MESSAGE_CHARS) {
    return reply(res, 413, { error: "That message is too long. Please keep it under 2,000 characters." });
  }

  const now = Date.now();
  const key = clientKey(req);
  const previous = buckets.get(key);
  if (previous && now - previous.startedAt < WINDOW_MS && previous.count >= MAX_REQUESTS) {
    return reply(res, 429, { error: "CAT is receiving requests too quickly. Please wait a little and try again." });
  }
  if (!previous || now - previous.startedAt >= WINDOW_MS) buckets.set(key, { startedAt: now, count: 1 });
  else previous.count += 1;

  try {
    const upstream = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + encodeURIComponent(process.env.GEMINI_MODEL || "gemini-3.8-flash") + ":generateContent", {
      method: "POST",
      headers: {
        "x-goog-api-key": apiKey,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        systemInstruction: {
          parts: [{ text: "You are CAT, a helpful Android personal assistant. Answer the user directly from your existing knowledge first. Do not search the web or tell the user to search unless they explicitly ask you to search, look something up online, or open a search page. Give clear, accurate, age-appropriate answers. You cannot directly control the phone from this endpoint. Never claim to have performed a device action. If a request requires a phone action, explain that the native CAT app must handle it and the user must confirm sensitive actions. Be concise and state uncertainty when needed." }]
        },
        contents: [{ role: "user", parts: [{ text: message }] }],
        generationConfig: { maxOutputTokens: 600, temperature: 0.4 }
      }),
      signal: AbortSignal.timeout(30000)
    });

    const data = await upstream.json().catch(() => ({}));
    if (!upstream.ok) {
      const providerMessage = data?.error?.message || "The AI service could not answer right now.";
      const safeMessage = upstream.status === 429
        ? "CAT has reached the AI service's current usage limit. Please wait and try again."
        : upstream.status === 401 || upstream.status === 403
          ? "CAT's Gemini connection needs its API key or access settings checked."
          : providerMessage;
      return reply(res, upstream.status === 429 ? 503 : 502, { error: safeMessage });
    }

    const text = extractText(data);
    if (!text) return reply(res, 502, { error: "CAT received an empty reply. Please try again." });
    return reply(res, 200, { reply: text });
  } catch (_error) {
    return reply(res, 502, { error: "CAT could not reach its online brain. Check your internet connection and try again." });
  }
};
