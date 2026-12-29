import http from "node:http";
import admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";
import { AccessToken } from "livekit-server-sdk";

const PORT = Number(process.env.PORT || 8080);
const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "starparty-db";
const LIVEKIT_URL = process.env.LIVEKIT_URL || "";
const LIVEKIT_API_KEY = process.env.LIVEKIT_API_KEY || "";
const LIVEKIT_API_SECRET = process.env.LIVEKIT_API_SECRET || "";
const SERVICE_ACCOUNT_JSON = process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "";

if (!admin.apps.length) {
  const projectId = process.env.GOOGLE_CLOUD_PROJECT || "stellar-provider-k3zd3";
  if (SERVICE_ACCOUNT_JSON) {
    const parsed = JSON.parse(SERVICE_ACCOUNT_JSON);
    admin.initializeApp({
      credential: admin.credential.cert(parsed),
      projectId: parsed.project_id || projectId,
    });
  } else {
    admin.initializeApp({ projectId });
  }
}

const db = getFirestore(DATABASE_ID);

function sendJson(res, status, payload) {
  res.writeHead(status, { "Content-Type": "application/json" });
  res.end(JSON.stringify(payload));
}

async function readJsonBody(req) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > 16 * 1024) {
      throw new Error("Payload too large");
    }
    chunks.push(chunk);
  }
  return chunks.length ? JSON.parse(Buffer.concat(chunks).toString("utf8")) : {};
}

const server = http.createServer(async (req, res) => {
  try {
    if (req.method === "GET" && (req.url === "/" || req.url === "/health")) {
      return sendJson(res, 200, {
        ok: true,
        service: "starparty-livekit-token-server",
        livekitConfigured: Boolean(LIVEKIT_URL && LIVEKIT_API_KEY && LIVEKIT_API_SECRET),
        databaseId: DATABASE_ID,
      });
    }

    if (req.method === "POST" && req.url === "/api/livekit-token") {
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
      const decoded = await admin.auth().verifyIdToken(idToken);
      const uid = decoded.uid;

      const body = await readJsonBody(req);
      const roomId = String(body.roomId || "").trim();
      if (!roomId || !/^[a-zA-Z0-9_-]{3,80}$/.test(roomId)) {
        return sendJson(res, 400, { error: "Invalid roomId." });
      }

      // Verify caller is authorized to access this room inside starparty-db
      const roomSnap = await db.collection("rooms").doc(roomId).get();
      if (!roomSnap.exists) {
        return sendJson(res, 404, { error: "Room not found." });
      }
      const room = roomSnap.data() || {};
      if (room.isClosed) {
        return sendJson(res, 410, { error: "Room is closed." });
      }
      const allowed =
        room.isPrivate === false ||
        room.originalHostId === uid ||
        (Array.isArray(room.memberIds) && room.memberIds.includes(uid)) ||
        (Array.isArray(room.invitedUserIds) && room.invitedUserIds.includes(uid));
      if (!allowed) {
        return sendJson(res, 403, { error: "Not authorized for this private room." });
      }

      const userSnap = await db.collection("users_public").doc(uid).get();
      const user = userSnap.data() || {};
      const displayName = String(user.nickname || decoded.name || "Viewer").slice(0, 30);
      const handle = String(user.handle || uid.slice(0, 8)).slice(0, 20);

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
    const msg = err && err.code && String(err.code).startsWith("auth/")
      ? "Invalid or expired Firebase ID token."
      : "Internal server error.";
    const status = msg.startsWith("Invalid") ? 401 : 500;
    return sendJson(res, status, { error: msg });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`StarParty LiveKit token server listening on :${PORT} (db=${DATABASE_ID})`);
});
