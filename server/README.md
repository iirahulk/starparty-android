# StarParty LiveKit Token Server (Zero-Key · 100% Free Hosting)

Lightweight Node.js 22 service that verifies a viewer's **Firebase Auth ID token** cryptographically using Google's public X.509 certificates and checks room access in **`starparty-db`** via Firestore REST using the caller's own token (**Security Rules enforced automatically!**) before minting a 1-hour **LiveKit** voice room JWT.

- **Zero Firebase service-account private keys needed!**
- **Zero `LIVEKIT_API_SECRET` ever shipped inside the Android APK!**

## Free Render Deploy (Only 3 Env Vars!)
- **Root Directory:** `server`
- **Build Command:** `npm install`
- **Start Command:** `npm start`
- **Health Check:** `/health`
- **Environment Variables:**
  1. `LIVEKIT_URL` (`wss://your-project.livekit.cloud`)
  2. `LIVEKIT_API_KEY`
  3. `LIVEKIT_API_SECRET`

## Endpoints
- `GET /` or `GET /health` — Readiness check (no secrets returned).
- `POST /api/livekit-token` — Headers: `Authorization: Bearer <firebase-id-token>`, Body: `{ "roomId": "<room-id>" }`.
