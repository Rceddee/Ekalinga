import { createRemoteJWKSet, importPKCS8, jwtVerify, SignJWT } from "jose";

const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
);
const MAX_REQUEST_BYTES = 5 * 1024 * 1024;
const MAX_TEXT_LENGTH = 30_000;
const MAX_CHAT_TURNS = 12;
const GOOGLE_OAUTH_URL = "https://oauth2.googleapis.com/token";
const FIRESTORE_SCOPE = "https://www.googleapis.com/auth/datastore";
const FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
let cachedServiceToken;
let cachedServiceTokenExpiresAt = 0;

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
    console.warn("Firebase authentication token rejected", error?.code ?? "verification_error");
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

async function getGoogleAccessToken(serviceAccount) {
  if (cachedServiceToken && Date.now() < cachedServiceTokenExpiresAt - 60_000) {
    return cachedServiceToken;
  }

  const privateKey = await importPKCS8(serviceAccount.private_key, "RS256");
  const assertion = await new SignJWT({ scope: `${FIRESTORE_SCOPE} ${FCM_SCOPE}` })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(serviceAccount.client_email)
    .setSubject(serviceAccount.client_email)
    .setAudience(GOOGLE_OAUTH_URL)
    .setIssuedAt()
    .setExpirationTime("1h")
    .sign(privateKey);
  const response = await fetch(GOOGLE_OAUTH_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion
    })
  });
  if (!response.ok) {
    throw new Error(`Google access token request failed (${response.status}).`);
  }
  const result = await response.json();
  if (typeof result.access_token !== "string" || !Number.isFinite(result.expires_in)) {
    throw new Error("Google access token response was invalid.");
  }
  cachedServiceToken = result.access_token;
  cachedServiceTokenExpiresAt = Date.now() + result.expires_in * 1000;
  return cachedServiceToken;
}

async function firestoreDocument(projectId, path, accessToken) {
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents/${path
    .split("/")
    .map(encodeURIComponent)
    .join("/")}`;
  const response = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` }
  });
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`Firestore document read failed (${response.status}).`);
  return response.json();
}

async function firestoreCollection(projectId, path, accessToken) {
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents/${path
    .split("/")
    .map(encodeURIComponent)
    .join("/")}?pageSize=100`;
  const response = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` }
  });
  if (!response.ok) throw new Error(`Firestore collection read failed (${response.status}).`);
  const result = await response.json();
  return Array.isArray(result.documents) ? result.documents : [];
}

async function createFirestoreDocument(projectId, collectionPath, documentId, fields, accessToken) {
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents/${collectionPath
    .split("/")
    .map(encodeURIComponent)
    .join("/")}?documentId=${encodeURIComponent(documentId)}`;
  const response = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `******`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ fields })
  });
  if (response.status === 409) return false;
  if (!response.ok) throw new Error(`Firestore document create failed (${response.status}).`);
  return true;
}

async function deleteFirestoreDocument(projectId, path, accessToken) {
  const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents/${path
    .split("/")
    .map(encodeURIComponent)
    .join("/")}`;
  const response = await fetch(url, {
    method: "DELETE",
    headers: { Authorization: `******` }
  });
  if (response.status === 404) return false;
  if (!response.ok) throw new Error(`Firestore document delete failed (${response.status}).`);
  return true;
}

function firestoreString(document, field) {
  const value = document?.fields?.[field];
  return typeof value?.stringValue === "string" ? value.stringValue : "";
}

async function dispatchSOSFamilyAlert(uid, body, env) {
  if (typeof body.incidentId !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(body.incidentId)) {
    throw new RequestError(400, "The SOS incident is invalid.");
  }
  if (typeof env.FCM_SERVICE_ACCOUNT_JSON !== "string" || env.FCM_SERVICE_ACCOUNT_JSON.length === 0) {
    throw new RequestError(503, "Family push alerts are not configured on the server.");
  }

  try {
    const accessToken = await getSOSServiceToken(env);
    const incident = await firestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/sosIncidents/${body.incidentId}`,
      accessToken
    );
    if (
      !incident ||
      firestoreString(incident, "seniorUserId") !== uid ||
      firestoreString(incident, "status") !== "ACTIVE"
    ) {
      throw new RequestError(404, "The active SOS incident could not be found.");
    }

    const members = await firestoreCollection(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/familyMembers`,
      accessToken
    );
    const recipientTokens = new Set();
    for (const member of members) {
      if (member.fields?.canAccessSOS?.booleanValue !== true) continue;
      const memberUid = member.name?.split("/").at(-1);
      if (!memberUid) continue;
      const profile = await firestoreDocument(
        env.FIREBASE_PROJECT_ID,
        `users/${memberUid}`,
        accessToken
      );
      if (
        firestoreString(profile, "role") !== "FAMILY" ||
        firestoreString(profile, "linkedSeniorId") !== uid
      ) continue;

      const tokenDocuments = await firestoreCollection(
        env.FIREBASE_PROJECT_ID,
        `users/${memberUid}/fcmTokens`,
        accessToken
      );
      for (const tokenDocument of tokenDocuments) {
        const token = firestoreString(tokenDocument, "token");
        if (token) recipientTokens.add(token);
      }
    }

    let sent = 0;
    for (const token of recipientTokens) {
      const response = await sendFCMData(accessToken, env.FIREBASE_PROJECT_ID, token, {
        type: "SOS",
        incidentId: body.incidentId,
        seniorUserId: uid,
        seniorName: firestoreString(incident, "seniorName"),
        locationLabel: firestoreString(incident, "locationLabel"),
        latitude: incident.fields?.latitude?.doubleValue?.toString() ?? "",
        longitude: incident.fields?.longitude?.doubleValue?.toString() ?? ""
      });
      if (response.ok) {
        sent += 1;
      } else {
        await response.body?.cancel();
        console.error(`FCM send failed (${response.status}).`);
      }
    }
    return jsonResponse({ sent, attempted: recipientTokens.size });
  } catch (error) {
    if (error instanceof RequestError) throw error;
    console.error(`SOS family alert dispatch failed: ${error.message}`);
    throw new RequestError(502, "Family push alerts could not be sent.");
  }
}

async function dispatchMedicationStockAlert(uid, body, env) {
  if (typeof body.medicationId !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(body.medicationId)) {
    throw new RequestError(400, "The medication is invalid.");
  }
  if (typeof env.FCM_SERVICE_ACCOUNT_JSON !== "string" || env.FCM_SERVICE_ACCOUNT_JSON.length === 0) {
    throw new RequestError(503, "Family push alerts are not configured on the server.");
  }

  try {
    const accessToken = await getSOSServiceToken(env);
    const medication = await firestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/medications/${body.medicationId}`,
      accessToken
    );
    if (
      !medication ||
      firestoreString(medication, "userId") !== uid ||
      medication.fields?.quantityRemaining?.integerValue !== "0"
    ) {
      throw new RequestError(404, "The out-of-stock medication could not be found.");
    }

    const senior = await firestoreDocument(env.FIREBASE_PROJECT_ID, `users/${uid}`, accessToken);
    if (firestoreString(senior, "role") !== "SENIOR") {
      throw new RequestError(403, "Medication alerts can only be sent for a senior account.");
    }
    const alertStatePath = `users/${uid}/medications/${body.medicationId}/alertState/outOfStock`;
    if (await firestoreDocument(env.FIREBASE_PROJECT_ID, alertStatePath, accessToken)) {
      return jsonResponse({ sent: 0, attempted: 0 });
    }

    const members = await firestoreCollection(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/familyMembers`,
      accessToken
    );
    const recipientTokens = new Set();
    for (const member of members) {
      if (member.fields?.canAccessPrescriptions?.booleanValue !== true) continue;
      const memberUid = member.name?.split("/").at(-1);
      if (!memberUid) continue;
      const profile = await firestoreDocument(
        env.FIREBASE_PROJECT_ID,
        `users/${memberUid}`,
        accessToken
      );
      if (
        firestoreString(profile, "role") !== "FAMILY" ||
        firestoreString(profile, "linkedSeniorId") !== uid
      ) continue;

      const tokenDocuments = await firestoreCollection(
        env.FIREBASE_PROJECT_ID,
        `users/${memberUid}/fcmTokens`,
        accessToken
      );
      for (const tokenDocument of tokenDocuments) {
        const token = firestoreString(tokenDocument, "token");
        if (token) recipientTokens.add(token);
      }
    }

    const claimed = await createFirestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/medications/${body.medicationId}/alertState`,
      "outOfStock",
      {
        medicationId: { stringValue: body.medicationId },
        createdAt: { timestampValue: new Date().toISOString() }
      },
      accessToken
    );
    if (!claimed) return jsonResponse({ sent: 0, attempted: 0 });

    let sent = 0;
    try {
      for (const token of recipientTokens) {
        const response = await sendFCMData(accessToken, env.FIREBASE_PROJECT_ID, token, {
          type: "MEDICATION_OUT_OF_STOCK",
          seniorUserId: uid,
          seniorName: firestoreString(senior, "name"),
          medicationId: body.medicationId,
          medicationName: firestoreString(medication, "name")
        });
        if (response.ok) {
          sent += 1;
        } else {
          await response.body?.cancel();
          console.error(`Medication stock FCM send failed (${response.status}).`);
        }
      }
    } catch (error) {
      if (sent === 0) {
        await deleteFirestoreDocument(env.FIREBASE_PROJECT_ID, alertStatePath, accessToken);
      }
      throw error;
    }
    if (sent === 0 && recipientTokens.size > 0) {
      await deleteFirestoreDocument(env.FIREBASE_PROJECT_ID, alertStatePath, accessToken);
    }
    return jsonResponse({ sent, attempted: recipientTokens.size });
  } catch (error) {
    if (error instanceof RequestError) throw error;
    console.error(`Medication stock family alert dispatch failed: ${error.message}`);
    throw new RequestError(502, "Family medication alerts could not be sent.");
  }
}

async function resetMedicationStockAlert(uid, body, env) {
  if (typeof body.medicationId !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(body.medicationId)) {
    throw new RequestError(400, "The medication is invalid.");
  }

  try {
    const accessToken = await getSOSServiceToken(env);
    const medication = await firestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/medications/${body.medicationId}`,
      accessToken
    );
    const quantity = Number(medication?.fields?.quantityRemaining?.integerValue);
    if (
      !medication ||
      firestoreString(medication, "userId") !== uid ||
      !Number.isSafeInteger(quantity) ||
      quantity <= 0
    ) {
      throw new RequestError(409, "Medication stock must be refilled before resetting its alert.");
    }

    const senior = await firestoreDocument(env.FIREBASE_PROJECT_ID, `users/${uid}`, accessToken);
    if (firestoreString(senior, "role") !== "SENIOR") {
      throw new RequestError(403, "Medication alerts can only be reset for a senior account.");
    }
    await deleteFirestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${uid}/medications/${body.medicationId}/alertState/outOfStock`,
      accessToken
    );
    return jsonResponse({ reset: true });
  } catch (error) {
    if (error instanceof RequestError) throw error;
    console.error(`Medication stock alert reset failed: ${error.message}`);
    throw new RequestError(502, "Medication alert state could not be reset.");
  }
}

async function getSOSServiceToken(env) {
  if (typeof env.FCM_SERVICE_ACCOUNT_JSON !== "string" || env.FCM_SERVICE_ACCOUNT_JSON.length === 0) {
    throw new RequestError(503, "Family push alerts are not configured on the server.");
  }
  let serviceAccount;
  try {
    serviceAccount = JSON.parse(env.FCM_SERVICE_ACCOUNT_JSON);
  } catch {
    throw new RequestError(503, "Family push alerts are not configured correctly.");
  }
  if (
    serviceAccount.project_id !== env.FIREBASE_PROJECT_ID ||
    typeof serviceAccount.client_email !== "string" ||
    typeof serviceAccount.private_key !== "string"
  ) {
    throw new RequestError(503, "Family push alerts are not configured correctly.");
  }
  return getGoogleAccessToken(serviceAccount);
}

async function sendFCMData(accessToken, projectId, token, data) {
  return fetch(
    `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        message: {
          token,
          android: { priority: "HIGH", ttl: "86400s" },
          data
        }
      })
    }
  );
}

async function acknowledgeSOSFamilyAlert(uid, body, env) {
  if (
    typeof body.incidentId !== "string" ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(body.incidentId) ||
    typeof body.seniorUserId !== "string" ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(body.seniorUserId)
  ) {
    throw new RequestError(400, "The SOS acknowledgement is invalid.");
  }

  try {
    const accessToken = await getSOSServiceToken(env);
    const path = `users/${body.seniorUserId}/sosIncidents/${body.incidentId}`;
    const incident = await firestoreDocument(env.FIREBASE_PROJECT_ID, path, accessToken);
    if (
      !incident ||
      firestoreString(incident, "seniorUserId") !== body.seniorUserId ||
      firestoreString(incident, "status") !== "ACTIVE" ||
      firestoreString(incident, "acknowledgedByUid") !== uid
    ) {
      throw new RequestError(403, "The SOS acknowledgement could not be verified.");
    }

    const membership = await firestoreDocument(
      env.FIREBASE_PROJECT_ID,
      `users/${body.seniorUserId}/familyMembers/${uid}`,
      accessToken
    );
    const profile = await firestoreDocument(env.FIREBASE_PROJECT_ID, `users/${uid}`, accessToken);
    if (
      membership?.fields?.canAccessSOS?.booleanValue !== true ||
      firestoreString(profile, "role") !== "FAMILY" ||
      firestoreString(profile, "linkedSeniorId") !== body.seniorUserId
    ) {
      throw new RequestError(403, "The SOS acknowledgement could not be verified.");
    }

    const recipientTokens = new Set();
    const familyMembers = await firestoreCollection(
      env.FIREBASE_PROJECT_ID,
      `users/${body.seniorUserId}/familyMembers`,
      accessToken
    );
    const eligibleFamilyIds = new Set(
      familyMembers
        .filter((member) => member.fields?.canAccessSOS?.booleanValue === true)
        .map((member) => member.name?.split("/").at(-1))
        .filter(Boolean)
    );
    eligibleFamilyIds.add(body.seniorUserId);
    for (const recipientUid of eligibleFamilyIds) {
      const tokenDocuments = await firestoreCollection(
        env.FIREBASE_PROJECT_ID,
        `users/${recipientUid}/fcmTokens`,
        accessToken
      );
      for (const tokenDocument of tokenDocuments) {
        const token = firestoreString(tokenDocument, "token");
        if (token) recipientTokens.add(token);
      }
    }

    let sent = 0;
    for (const token of recipientTokens) {
      const response = await sendFCMData(
        accessToken,
        env.FIREBASE_PROJECT_ID,
        token,
        { type: "SOS_ACK", incidentId: body.incidentId }
      );
      if (response.ok) {
        sent += 1;
      } else {
        await response.body?.cancel();
        console.error(`FCM acknowledgement send failed (${response.status}).`);
      }
    }
    return jsonResponse({ sent, attempted: recipientTokens.size });
  } catch (error) {
    if (error instanceof RequestError) throw error;
    console.error(`SOS acknowledgement dispatch failed: ${error.message}`);
    throw new RequestError(502, "SOS acknowledgement alerts could not be sent.");
  }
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
    try {
      const rawBody = await request.text();
      if (new TextEncoder().encode(rawBody).byteLength > MAX_REQUEST_BYTES) {
        throw new RequestError(413, "The AI request is too large.");
      }

      const body = JSON.parse(rawBody);
      if (body?.action === "sos-dispatch") {
        return await dispatchSOSFamilyAlert(uid, body, env);
      }
      if (body?.action === "sos-ack") {
        return await acknowledgeSOSFamilyAlert(uid, body, env);
      }
      if (body?.action === "medication-stock-alert") {
        return await dispatchMedicationStockAlert(uid, body, env);
      }
      if (body?.action === "medication-stock-reset") {
        return await resetMedicationStockAlert(uid, body, env);
      }
      if (typeof env.GEMINI_API_KEY !== "string" || env.GEMINI_API_KEY.length === 0) {
        return jsonResponse({ error: "The AI service is not configured." }, 503);
      }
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
        const errorBody = await response.text();
        let providerMessage;
        try {
          const parsedError = JSON.parse(errorBody);
          if (typeof parsedError.error?.message === "string") {
            providerMessage = parsedError.error.message;
          }
        } catch (error) {
          if (!(error instanceof SyntaxError)) throw error;
        }

        const detail = providerMessage?.replace(/\s+/g, " ").trim().slice(0, 240);
        console.error(
          `Gemini API request failed (${response.status})${detail ? `: ${detail}` : ""}`
        );
        return jsonResponse({
          error: `Gemini API request failed (HTTP ${response.status})${detail ? `: ${detail}` : "."}`
        }, 502);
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
