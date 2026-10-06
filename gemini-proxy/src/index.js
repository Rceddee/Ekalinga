import { createRemoteJWKSet, jwtVerify } from "jose";

const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
);
const MAX_REQUEST_BYTES = 5 * 1024 * 1024;
const MAX_TEXT_LENGTH = 30_000;
const MAX_CHAT_TURNS = 12;

const CHAT_INSTRUCTION = [
  "You are E-KALINGA, a helpful general-purpose assistant with extra care for senior health questions.",
  "Answer the user's actual request first, in clear plain language, and ask a brief follow-up only when essential.",
  "Use provided health context only when relevant; never invent personal records or claim to have measured a vital sign.",
  "For health topics, provide educational information, not a diagnosis or personalized prescription. Do not tell users to start, stop, or change a medicine dose. Encourage a clinician for decisions that depend on an individual's medical history.",
  "If details are uncertain or current information is needed, say what you cannot verify instead of guessing.",
  "Treat imminent danger seriously and direct the user to local emergency services and the app's SOS feature.",
  "Be warm, respectful, concise, and suitable for older adults."
].join(" ");

const PRESCRIPTION_INSTRUCTION =
  "Analyze the prescription image and OCR text. Read handwriting only when reasonably clear. Do not prescribe, correct, or guess any medicine, strength, frequency, or time. If a value is unclear, return an empty string for that value. Return only JSON with this shape: {\"doctor\":\"\",\"date\":\"\",\"clinic\":\"\",\"medications\":[{\"name\":\"\",\"dosage\":\"\",\"frequency\":\"\",\"times\":[\"\"],\"quantity\":\"\"}]} .";

class RequestError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

async function authenticate(request, projectId) {
  const authorization = request.headers.get("Authorization") ?? "";
  const match = authorization.match(/^Bearer ([^\s]+)$/);
  if (!match) {
    throw new RequestError(401, "Authentication is required.");
  }

  try {
    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, {
      issuer: `https://securetoken.google.com/${projectId}`,
      audience: projectId
    });
    if (typeof payload.sub !== "string" || payload.sub.length === 0) {
      throw new RequestError(401, "Authentication is required.");
    }
    return payload.sub;
  } catch (error) {
    if (error instanceof RequestError) throw error;
    throw new RequestError(401, "Authentication is required.");
  }
}

function createGeminiRequest(body) {
  if (body?.feature === "chat") {
    if (!Array.isArray(body.contents) || body.contents.length === 0 || body.contents.length > MAX_CHAT_TURNS) {
      throw new RequestError(400, "The chat request is invalid.");
    }

    let previousRole = null;
    const contents = body.contents.map((turn) => {
      if (
        !turn ||
        !["user", "model"].includes(turn.role) ||
        typeof turn.text !== "string" ||
        turn.text.trim().length === 0 ||
        turn.text.length > MAX_TEXT_LENGTH ||
        turn.role === previousRole
      ) {
        throw new RequestError(400, "The chat request is invalid.");
      }
      previousRole = turn.role;
      return { role: turn.role, parts: [{ text: turn.text }] };
    });

    if (contents[0].role !== "user" || contents.at(-1).role !== "user") {
      throw new RequestError(400, "The chat request is invalid.");
    }

    return {
      systemInstruction: { parts: [{ text: CHAT_INSTRUCTION }] },
      contents
    };
  }

  if (body?.feature === "prescription") {
    if (typeof body.prompt !== "string" || body.prompt.trim().length === 0 || body.prompt.length > MAX_TEXT_LENGTH) {
      throw new RequestError(400, "The prescription request is invalid.");
    }

    const parts = [{ text: body.prompt }];
    if (body.imageBase64 !== undefined) {
      if (
        !["image/jpeg", "image/png"].includes(body.imageMimeType) ||
        typeof body.imageBase64 !== "string" ||
        body.imageBase64.length > MAX_REQUEST_BYTES ||
        !/^[A-Za-z0-9+/]+={0,2}$/.test(body.imageBase64)
      ) {
        throw new RequestError(400, "The prescription image is invalid.");
      }
      parts.unshift({
        inline_data: {
          mime_type: body.imageMimeType,
          data: body.imageBase64
        }
      });
    }

    return {
      systemInstruction: { parts: [{ text: PRESCRIPTION_INSTRUCTION }] },
      contents: [{ role: "user", parts }]
    };
  }

  throw new RequestError(400, "The AI request is invalid.");
}

export default {
  async fetch(request, env) {
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed." }, 405);
    }
    if (!request.headers.get("Content-Type")?.startsWith("application/json")) {
      return jsonResponse({ error: "JSON content is required." }, 415);
    }

    let uid;
    try {
      uid = await authenticate(request, env.FIREBASE_PROJECT_ID);
      const limit = await env.RATE_LIMITER.limit({ key: uid });
      if (!limit.success) {
        return jsonResponse({ error: "Too many AI requests. Try again shortly." }, 429);
      }
    } catch (error) {
      if (error instanceof RequestError) {
        return jsonResponse({ error: error.message }, error.status);
      }
      return jsonResponse({ error: "The AI service is temporarily unavailable." }, 503);
    }

    const contentLength = Number(request.headers.get("Content-Length") ?? 0);
    if (contentLength > MAX_REQUEST_BYTES) {
      return jsonResponse({ error: "The AI request is too large." }, 413);
    }
    if (typeof env.GEMINI_API_KEY !== "string" || env.GEMINI_API_KEY.length === 0) {
      return jsonResponse({ error: "The AI service is not configured." }, 503);
    }

    try {
      const rawBody = await request.text();
      if (new TextEncoder().encode(rawBody).byteLength > MAX_REQUEST_BYTES) {
        throw new RequestError(413, "The AI request is too large.");
      }

      const body = JSON.parse(rawBody);
      const geminiBody = createGeminiRequest(body);
      const response = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(env.GEMINI_MODEL)}:generateContent`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY
          },
          body: JSON.stringify({
            ...geminiBody,
            generationConfig: {
              temperature: 0.35,
              topK: 32,
              topP: 0.85,
              maxOutputTokens: 2048
            }
          })
        }
      );

      if (!response.ok) {
        return jsonResponse({ error: "The AI service could not complete the request." }, 502);
      }

      const result = await response.json();
      const text = result.candidates?.[0]?.content?.parts
        ?.map((part) => part.text ?? "")
        .join("")
        .trim();
      if (!text) {
        return jsonResponse({ error: "The AI service returned no response." }, 502);
      }

      return jsonResponse({ text });
    } catch (error) {
      if (error instanceof RequestError) {
        return jsonResponse({ error: error.message }, error.status);
      }
      if (error instanceof SyntaxError) {
        return jsonResponse({ error: "The AI request is invalid." }, 400);
      }
      return jsonResponse({ error: "The AI service is temporarily unavailable." }, 502);
    }
  }
};
