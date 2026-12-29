import crypto from "node:crypto";
import http from "node:http";
import { AccessToken } from "livekit-server-sdk";

const PORT = Number(process.env.PORT || 8080);
const PROJECT_ID = process.env.FIREBASE_PROJECT_ID || "stellar-provider-k3zd3";
const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "starparty-db";
const LIVEKIT_URL = (process.env.LIVEKIT_URL || "").trim();
const LIVEKIT_API_KEY = (process.env.LIVEKIT_API_KEY || "").trim();
const LIVEKIT_API_SECRET = (process.env.LIVEKIT_API_SECRET || "").trim();

const GOOGLE_CERTS_URL =
  "https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com";

let cachedCerts = { certs: null, expiresAt: 0 };

function sendJson(res, status, payload) {
  res.writeHead(status, { "Content-Type": "application/json" });
  res.end(JSON.stringify(payload));
}

async function readJsonBody(req) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > 16 * 1024) throw new Error("Payload too large");
    chunks.push(chunk);
  }
  return chunks.length ? JSON.parse(Buffer.concat(chunks).toString("utf8")) : {};
}

function base64UrlToBuffer(str) {
  const pad = "=".repeat((4 - (str.length % 4)) % 4);
  return Buffer.from((str + pad).replace(/-/g, "+").replace(/_/g, "/"), "base64");
}

async function getGoogleCerts() {
  if (cachedCerts.certs && Date.now() < cachedCerts.expiresAt) {
    return cachedCerts.certs;
  }
  const resp = await fetch(GOOGLE_CERTS_URL);
  if (!resp.ok) throw new Error(`Failed to fetch Google certs (${resp.status})`);
  const certs = await resp.json();
  const cc = resp.headers.get("cache-control") || "";
  const match = cc.match(/max-age=(\d+)/);
  const ttlMs = match ? Number(match[1]) * 1000 : 3600_000;
  cachedCerts = { certs, expiresAt: Date.now() + Math.max(60_000, ttlMs) };
  return certs;
}

/**
 * Cryptographically verifies a Firebase Auth ID token using Google's public X.509 certificates.
 * Requires zero Firebase service-account private keys!
 */
async function verifyFirebaseIdToken(idToken) {
  const parts = idToken.split(".");
  if (parts.length !== 3) throw new Error("Invalid token format");
  const header = JSON.parse(base64UrlToBuffer(parts[0]).toString("utf8"));
  const payload = JSON.parse(base64UrlToBuffer(parts[1]).toString("utf8"));

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported token algorithm");
  }
  const certs = await getGoogleCerts();
  const cert = certs[header.kid];
  if (!cert) throw new Error("Unknown signing key");

  const verifier = crypto.createVerify("RSA-SHA256");
  verifier.update(`${parts[0]}.${parts[1]}`);
  verifier.end();
  const sigOk = verifier.verify(cert, base64UrlToBuffer(parts[2]));
  if (!sigOk) throw new Error("Invalid token signature");

  const nowSec = Math.floor(Date.now() / 1000);
  if (payload.aud !== PROJECT_ID) throw new Error("Invalid audience");
  if (payload.iss !== `https://securetoken.google.com/${PROJECT_ID}`) {
    throw new Error("Invalid issuer");
  }
  if (!payload.sub || typeof payload.sub !== "string") {
    throw new Error("Missing subject");
  }
  if (typeof payload.exp !== "number" || payload.exp <= nowSec) {
    throw new Error("Token expired");
  }
  if (typeof payload.iat !== "number" || payload.iat > nowSec + 60) {
    throw new Error("Invalid issued-at");
  }
  return payload;
}

/**
 * Reads a Firestore document via REST using the caller's own verified Firebase ID token,
 * so Firestore Security Rules enforce private/public room ACLs automatically.
 */
async function fetchFirestoreDoc(docPath, idToken) {
  const url =
    `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}` +
    `/databases/${DATABASE_ID}/documents/${docPath}`;
  const resp = await fetch(url, {
    headers: { Authorization: `Bearer ${idToken}` },
  });
  return { status: resp.status, body: resp.ok ? await resp.json() : null };
}

const server = http.createServer(async (req, res) => {
  try {
    const path = (req.url || "/").split("?")[0];
    if (req.method === "GET" && (path === "/" || path === "/health")) {
      return sendJson(res, 200, {
        ok: true,
        service: "starparty-livekit-token-server",
        authMode: "zero-key-firebase-jwt",
        livekitConfigured: Boolean(LIVEKIT_URL && LIVEKIT_API_KEY && LIVEKIT_API_SECRET),
        projectId: PROJECT_ID,
        databaseId: DATABASE_ID,
      });
    }

    if (req.method === "POST" && path === "/api/livekit-token") {
      if (!LIVEKIT_URL || !LIVEKIT_API_KEY || !LIVEKIT_API_SECRET) {
        return sendJson(res, 503, {
          error: "LiveKit server credentials are not configured yet.",
        });
      }

      const authHeader = req.headers.authorization || "";
      if (!authHeader.startsWith("Bearer ")) {
        return sendJson(res, 401, { error: "Missing Firebase ID token." });
      }
      const idToken = authHeader.slice(7).trim();

      let decoded;
      try {
        decoded = await verifyFirebaseIdToken(idToken);
      } catch {
        return sendJson(res, 401, { error: "Invalid or expired Firebase ID token." });
      }
      const uid = decoded.sub;

      const body = await readJsonBody(req);
      const roomId = String(body.roomId || "").trim();
      if (!roomId || !/^[a-zA-Z0-9_-]{3,80}$/.test(roomId)) {
        return sendJson(res, 400, { error: "Invalid roomId." });
      }

      // Firestore Security Rules enforce public vs private room access using caller's ID token
      const roomRes = await fetchFirestoreDoc(`rooms/${roomId}`, idToken);
      if (roomRes.status === 404) {
        return sendJson(res, 404, { error: "Room not found." });
      }
      if (roomRes.status === 403 || roomRes.status === 401) {
        return sendJson(res, 403, { error: "Not authorized for this private room." });
      }
      if (!roomRes.body) {
        return sendJson(res, 502, { error: "Failed to check room access." });
      }

      const fields = roomRes.body.fields || {};
      if (fields.isClosed?.booleanValue === true) {
        return sendJson(res, 410, { error: "Room is closed." });
      }

      // Look up PII-free display identity for LiveKit participant metadata
      const userRes = await fetchFirestoreDoc(`users_public/${uid}`, idToken);
      const uFields = userRes.body?.fields || {};
      const displayName = String(
        uFields.nickname?.stringValue || decoded.name || "Viewer"
      ).slice(0, 30);
      const handle = String(uFields.handle?.stringValue || uid.slice(0, 8)).slice(0, 20);

      const token = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET, {
        identity: uid,
        name: `${displayName} (@${handle})`,
        ttl: "1h",
      });
      token.addGrant({
        room: roomId,
        roomJoin: true,
        canPublish: true,
        canSubscribe: true,
        canPublishData: false,
      });

      return sendJson(res, 200, {
        url: LIVEKIT_URL,
        token: await token.toJwt(),
        roomId,
        expiresInSeconds: 3600,
      });
    }

    return sendJson(res, 404, { error: "Not found" });
  } catch (err) {
    console.error("Token server error:", err?.message || err);
    return sendJson(res, 500, { error: "Internal server error." });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(
    `StarParty zero-key LiveKit token server listening on :${PORT} (project=${PROJECT_ID}, db=${DATABASE_ID})`
  );
});
