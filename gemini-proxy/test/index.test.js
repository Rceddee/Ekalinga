import assert from "node:assert/strict";
import { afterEach, test } from "node:test";
import { exportJWK, exportPKCS8, generateKeyPair, SignJWT } from "jose";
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
  let failGemini = false;
  let sosBackendMode = false;
  let fcmRequest;
  globalThis.fetch = async (url, init) => {
    if (String(url).includes("googleapis.com/service_accounts")) {
      return Response.json({ keys: [jwk] });
    }
    if (sosBackendMode) {
      const requestUrl = String(url);
      if (requestUrl === "https://oauth2.googleapis.com/token") {
        return Response.json({ access_token: "service-access-token", expires_in: 3600 });
      }
      if (requestUrl.includes("/documents/users/test-user/sosIncidents/incident-1")) {
        return Response.json({
          fields: {
            id: { stringValue: "incident-1" },
            seniorUserId: { stringValue: "test-user" },
            seniorName: { stringValue: "Test Senior" },
            status: { stringValue: "ACTIVE" },
            locationLabel: { stringValue: "Manila" },
            latitude: { doubleValue: 14.6 },
            longitude: { doubleValue: 120.98 }
          }
        });
      }
      if (requestUrl.includes("/documents/users/test-user/familyMembers?")) {
        return Response.json({
          documents: [{
            name: "projects/test-project/databases/(default)/documents/users/test-user/familyMembers/family-user",
            fields: { canAccessSOS: { booleanValue: true } }
          }]
        });
      }
      if (requestUrl.endsWith("/documents/users/family-user")) {
        return Response.json({
          fields: {
            role: { stringValue: "FAMILY" },
            linkedSeniorId: { stringValue: "test-user" }
          }
        });
      }
      if (requestUrl.includes("/documents/users/family-user/fcmTokens?")) {
        return Response.json({
          documents: [{
            name: "projects/test-project/databases/(default)/documents/users/family-user/fcmTokens/device-1",
            fields: { token: { stringValue: "family-device-token" } }
          }]
        });
      }
      if (requestUrl.includes("fcm.googleapis.com")) {
        fcmRequest = JSON.parse(init.body);
        return Response.json({ name: "projects/test-project/messages/message-1" });
      }
      throw new Error(`Unexpected SOS backend request: ${requestUrl}`);
    }
    geminiRequest = { url: String(url), init };
    if (failGemini) {
      return Response.json({
        error: {
          message: "API key not valid. Please pass a valid API key.",
          status: "INVALID_ARGUMENT"
        }
      }, { status: 400 });
    }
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

  const sosResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ action: "sos-dispatch", incidentId: "incident-1" })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      RATE_LIMITER: { limit: async ({ key }) => ({ success: key === "test-user" }) }
    }
  );
  assert.equal(sosResponse.status, 503);
  assert.deepEqual(await sosResponse.json(), {
    error: "Family push alerts are not configured on the server."
  });

  const acknowledgementResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        action: "sos-ack",
        seniorUserId: "test-senior",
        incidentId: "incident-1"
      })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      RATE_LIMITER: { limit: async ({ key }) => ({ success: key === "test-user" }) }
    }
  );
  assert.equal(acknowledgementResponse.status, 503);
  assert.deepEqual(await acknowledgementResponse.json(), {
    error: "Family push alerts are not configured on the server."
  });

  const { privateKey: servicePrivateKey } = await generateKeyPair("RS256", { extractable: true });
  const serviceAccount = JSON.stringify({
    project_id: projectId,
    client_email: "sos-worker@test-project.iam.gserviceaccount.com",
    private_key: await exportPKCS8(servicePrivateKey)
  });
  sosBackendMode = true;
  const configuredSOSResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ action: "sos-dispatch", incidentId: "incident-1" })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  sosBackendMode = false;
  assert.equal(configuredSOSResponse.status, 200);
  assert.deepEqual(await configuredSOSResponse.json(), { sent: 1, attempted: 1 });
  assert.equal(fcmRequest.message.token, "family-device-token");
  assert.equal(fcmRequest.message.data.type, "SOS");
  assert.equal(fcmRequest.message.data.incidentId, "incident-1");

  failGemini = true;
  const upstreamErrorResponse = await worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: ["Bearer", token].join(" "),
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        feature: "chat",
        contents: [{ role: "user", text: "Trigger upstream error" }]
      })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      GEMINI_MODEL: "gemini-test",
      GEMINI_API_KEY: "test-secret",
      RATE_LIMITER: { limit: async ({ key }) => ({ success: key === "test-user" }) }
    }
  );

  assert.equal(upstreamErrorResponse.status, 502);
  assert.deepEqual(await upstreamErrorResponse.json(), {
    error: "Gemini API request failed (HTTP 400): API key not valid. Please pass a valid API key."
  });
  failGemini = false;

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
