# StarParty LiveKit Token Server (100% Free Hosting Ready)

Lightweight Node.js 22 service that verifies a viewer's **Firebase Auth ID token** and checks room membership in **`starparty-db`** before minting a 1-hour **LiveKit** voice room JWT.

This keeps `LIVEKIT_API_SECRET` strictly server-side — it is **never** bundled into the Android APK.

## Free Hosting (No GCP Upgrade Required)
Deploy `server/` on any free Node.js host with secret environment variables (such as **Render Free**, **Koyeb**, or **Railway**):
- **Root Directory:** `server`
- **Build Command:** `npm install`
- **Start Command:** `npm start`
- **Health Check:** `/` or `/health`

### Required Secret Environment Variables
- `LIVEKIT_URL` (`wss://your-project.livekit.cloud`)
- `LIVEKIT_API_KEY`
- `LIVEKIT_API_SECRET`
- `FIREBASE_SERVICE_ACCOUNT_JSON` *(only needed outside GCP — JSON key from Firebase Console → Project Settings → Service accounts)*
- `FIRESTORE_DATABASE_ID` = `starparty-db` *(optional default)*

## Endpoints
- `GET /` or `GET /health` — Readiness check (no secrets returned).
- `POST /api/livekit-token` — Headers: `Authorization: Bearer <firebase-id-token>`, Body: `{ "roomId": "<room-id>" }`.
