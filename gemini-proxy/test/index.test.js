import assert from "node:assert/strict";
import { afterEach, test } from "node:test";
import { exportJWK, generateKeyPair, SignJWT } from "jose";
import worker from "../src/index.js";

const originalFetch = globalThis.fetch;

afterEach(() => {
  globalThis.fetch = originalFetch;
});

test("rejects non-POST requests without contacting Gemini", async () => {
  const response = await worker.fetch(new Request("https://worker.test/", { method: "GET" }), {});

  assert.equal(response.status, 405);
  assert.deepEqual(await response.json(), { error: "Method not allowed." });
});

test("requires a Firebase bearer token", async () => {
  const response = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: "{}"
    }),
    { FIREBASE_PROJECT_ID: "test-project" }
  );

  assert.equal(response.status, 401);
});

test("verifies Firebase identity, rate limits per user, and proxies chat without exposing the key in the URL", async () => {
  const { privateKey, publicKey } = await generateKeyPair("RS256");
  const jwk = await exportJWK(publicKey);
  jwk.kid = "test-key";
  jwk.alg = "RS256";
  jwk.use = "sig";
  const projectId = "test-project";
  const token = await new SignJWT({})
    .setProtectedHeader({ alg: "RS256", kid: jwk.kid })
    .setIssuer(`https://securetoken.google.com/${projectId}`)
    .setAudience(projectId)
    .setSubject("test-user")
    .setIssuedAt()
    .setExpirationTime("5m")
    .sign(privateKey);

  let geminiRequest;
  globalThis.fetch = async (url, init) => {
    if (String(url).includes("googleapis.com/service_accounts")) {
      return Response.json({ keys: [jwk] });
    }
    geminiRequest = { url: String(url), init };
    return Response.json({
      candidates: [{ content: { parts: [{ text: "Hello from Gemini." }] } }]
    });
  };

  const response = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        feature: "chat",
        contents: [
          { role: "user", text: "Health context" },
          { role: "model", text: "Context received" },
          { role: "user", text: "Hello" }
        ]
      })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      GEMINI_MODEL: "gemini-test",
      GEMINI_API_KEY: "test-secret",
      RATE_LIMITER: { limit: async ({ key }) => ({ success: key === "test-user" }) }
    }
  );

  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { text: "Hello from Gemini." });
  assert.equal(geminiRequest.init.headers["x-goog-api-key"], "test-secret");
  assert.equal(geminiRequest.url.includes("test-secret"), false);

  const prescriptionResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        feature: "prescription",
        prompt: "Read the prescription.",
        imageMimeType: "image/jpeg",
        imageBase64: "aGVsbG8="
      })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      GEMINI_MODEL: "gemini-test",
      GEMINI_API_KEY: "test-secret",
      RATE_LIMITER: { limit: async ({ key }) => ({ success: key === "test-user" }) }
    }
  );

  assert.equal(prescriptionResponse.status, 200);
  const geminiBody = JSON.parse(geminiRequest.init.body);
  assert.deepEqual(geminiBody.contents[0].parts[0].inline_data, {
    mime_type: "image/jpeg",
    data: "aGVsbG8="
  });

  const limitedResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: "{}"
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      RATE_LIMITER: { limit: async () => ({ success: false }) }
    }
  );

  assert.equal(limitedResponse.status, 429);
});
