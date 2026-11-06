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
  let acknowledgementBackendMode = false;
  let acknowledgementHasPermission = true;
  let acknowledgementByUid = "test-user";
  let acknowledgementIncidentStatus = "ACTIVE";
  let medicationStockMode = false;
  let medicationStock = "0";
  let stockAlertStateExists = false;
  let familyCanAccessPrescriptions = true;
  let fcmRequest;
  const fcmRequests = [];
  globalThis.fetch = async (url, init) => {
    if (String(url).includes("googleapis.com/service_accounts")) {
      return Response.json({ keys: [jwk] });
    }
    if (sosBackendMode || acknowledgementBackendMode || medicationStockMode) {
      const requestUrl = String(url);
      if (requestUrl === "https://oauth2.googleapis.com/token") {
        return Response.json({ access_token: "service-access-token", expires_in: 3600 });
      }
      if (
        acknowledgementBackendMode &&
        requestUrl.endsWith("/documents/users/test-senior/sosIncidents/incident-1")
      ) {
        return Response.json({
          fields: {
            seniorUserId: { stringValue: "test-senior" },
            status: { stringValue: acknowledgementIncidentStatus },
            acknowledgedByUid: { stringValue: acknowledgementByUid }
          }
        });
      }
      if (
        acknowledgementBackendMode &&
        requestUrl.endsWith("/documents/users/test-senior/familyMembers/test-user")
      ) {
        return Response.json({
          fields: { canAccessSOS: { booleanValue: acknowledgementHasPermission } }
        });
      }
      if (acknowledgementBackendMode && requestUrl.endsWith("/documents/users/test-user")) {
        return Response.json({
          fields: {
            role: { stringValue: "FAMILY" },
            linkedSeniorId: { stringValue: "test-senior" }
          }
        });
      }
      if (
        acknowledgementBackendMode &&
        requestUrl.includes("/documents/users/test-senior/familyMembers?")
      ) {
        return Response.json({
          documents: [{
            name: "projects/test-project/databases/(default)/documents/users/test-senior/familyMembers/test-user",
            fields: { canAccessSOS: { booleanValue: true } }
          }]
        });
      }
      if (
        acknowledgementBackendMode &&
        (requestUrl.includes("/documents/users/test-user/fcmTokens?") ||
          requestUrl.includes("/documents/users/test-senior/fcmTokens?"))
      ) {
        const owner = requestUrl.includes("/users/test-senior/fcmTokens?")
          ? "test-senior"
          : "test-user";
        return Response.json({
          documents: [{
            name: `projects/test-project/databases/(default)/documents/users/${owner}/fcmTokens/device-1`,
            fields: { token: { stringValue: `${owner}-device-token` } }
          }]
        });
      }
      if (
        medicationStockMode &&
        requestUrl.endsWith("/documents/users/test-user/medications/med-1/alertState/outOfStock")
      ) {
        if (init?.method === "DELETE") {
          stockAlertStateExists = false;
          return new Response(null, { status: 200 });
        }
        return stockAlertStateExists
          ? Response.json({ fields: { medicationId: { stringValue: "med-1" } } })
          : new Response(null, { status: 404 });
      }
      if (
        medicationStockMode &&
        init?.method === "POST" &&
        requestUrl.includes("/documents/users/test-user/medications/med-1/alertState?documentId=outOfStock")
      ) {
        if (stockAlertStateExists) return new Response(null, { status: 409 });
        stockAlertStateExists = true;
        return Response.json({ name: "alertState/outOfStock" });
      }
      if (medicationStockMode && requestUrl.endsWith("/documents/users/test-user/medications/med-1")) {
        return Response.json({
          fields: {
            userId: { stringValue: "test-user" },
            name: { stringValue: "Daily medicine" },
            quantityRemaining: { integerValue: medicationStock }
          }
        });
      }
      if (medicationStockMode && requestUrl.endsWith("/documents/users/test-user")) {
        return Response.json({
          fields: {
            name: { stringValue: "Test Senior" },
            role: { stringValue: "SENIOR" }
          }
        });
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
            fields: {
              canAccessSOS: { booleanValue: true },
              canAccessPrescriptions: { booleanValue: familyCanAccessPrescriptions }
            }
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
        fcmRequests.push(fcmRequest);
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

  acknowledgementBackendMode = true;
  const acknowledgementMessageStart = fcmRequests.length;
  const configuredAcknowledgementResponse = await worker.fetch(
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
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  assert.equal(configuredAcknowledgementResponse.status, 200);
  assert.deepEqual(await configuredAcknowledgementResponse.json(), { sent: 2, attempted: 2 });
  const acknowledgementMessages = fcmRequests.slice(acknowledgementMessageStart);
  assert.equal(acknowledgementMessages.length, 2);
  assert.ok(acknowledgementMessages.every(
    ({ message }) =>
      message.data.type === "SOS_ACK" && message.data.incidentId === "incident-1"
  ));

  const sentBeforeDeniedAcknowledgement = fcmRequests.length;
  acknowledgementHasPermission = false;
  const deniedAcknowledgementResponse = await worker.fetch(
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
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  assert.equal(deniedAcknowledgementResponse.status, 403);
  assert.equal(fcmRequests.length, sentBeforeDeniedAcknowledgement);
  acknowledgementHasPermission = true;
  acknowledgementByUid = "another-user";
  const mismatchedAcknowledgementResponse = await worker.fetch(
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
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  assert.equal(mismatchedAcknowledgementResponse.status, 403);
  assert.equal(fcmRequests.length, sentBeforeDeniedAcknowledgement);

  acknowledgementByUid = "test-user";
  acknowledgementIncidentStatus = "RESOLVED";
  const inactiveAcknowledgementResponse = await worker.fetch(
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
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  assert.equal(inactiveAcknowledgementResponse.status, 403);
  assert.equal(fcmRequests.length, sentBeforeDeniedAcknowledgement);

  acknowledgementBackendMode = false;
  acknowledgementIncidentStatus = "ACTIVE";

  medicationStockMode = true;
  const requestStockAction = (action) => worker.fetch(
    new Request("https://worker.test/", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ action, medicationId: "med-1" })
    }),
    {
      FIREBASE_PROJECT_ID: projectId,
      FCM_SERVICE_ACCOUNT_JSON: serviceAccount,
      RATE_LIMITER: { limit: async () => ({ success: true }) }
    }
  );
  const stockAlertResponse = await requestStockAction("medication-stock-alert");
  assert.equal(stockAlertResponse.status, 200);
  assert.deepEqual(await stockAlertResponse.json(), { sent: 1, attempted: 1 });
  assert.equal(fcmRequest.message.data.type, "MEDICATION_OUT_OF_STOCK");
  assert.equal(fcmRequest.message.data.medicationId, "med-1");
  assert.equal(fcmRequest.message.data.medicationName, "Daily medicine");
  assert.equal(fcmRequest.message.data.seniorName, "Test Senior");

  const sentBeforeDuplicateAlert = fcmRequests.length;
  const duplicateStockAlertResponse = await requestStockAction("medication-stock-alert");
  assert.equal(duplicateStockAlertResponse.status, 200);
  assert.deepEqual(await duplicateStockAlertResponse.json(), { sent: 0, attempted: 0 });
  assert.equal(fcmRequests.length, sentBeforeDuplicateAlert);

  const resetBeforeRefillResponse = await requestStockAction("medication-stock-reset");
  assert.equal(resetBeforeRefillResponse.status, 409);
  assert.equal(stockAlertStateExists, true);

  medicationStock = "30";
  const stockAlertResetResponse = await requestStockAction("medication-stock-reset");
  assert.equal(stockAlertResetResponse.status, 200);
  assert.deepEqual(await stockAlertResetResponse.json(), { reset: true });

  medicationStock = "0";
  const refilledThenDepletedResponse = await requestStockAction("medication-stock-alert");
  assert.equal(refilledThenDepletedResponse.status, 200);
  assert.deepEqual(await refilledThenDepletedResponse.json(), { sent: 1, attempted: 1 });
  assert.equal(fcmRequests.length, sentBeforeDuplicateAlert + 1);

  medicationStock = "30";
  const secondStockAlertResetResponse = await requestStockAction("medication-stock-reset");
  assert.equal(secondStockAlertResetResponse.status, 200);
  assert.deepEqual(await secondStockAlertResetResponse.json(), { reset: true });
  medicationStock = "0";
  familyCanAccessPrescriptions = false;
  const restrictedStockAlertResponse = await requestStockAction("medication-stock-alert");
  assert.equal(restrictedStockAlertResponse.status, 200);
  assert.deepEqual(await restrictedStockAlertResponse.json(), { sent: 0, attempted: 0 });

  familyCanAccessPrescriptions = true;
  medicationStock = "1";
  const inStockResponse = await requestStockAction("medication-stock-alert");
  assert.equal(inStockResponse.status, 404);
  medicationStockMode = false;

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
