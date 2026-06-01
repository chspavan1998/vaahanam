# Vaahanam Rapido Capture (Chrome extension)

One-time install so Rapido sessions are captured automatically when you log in on `m.rapido.bike` — no copy/paste.

## Install

1. Chrome → `chrome://extensions`
2. Enable **Developer mode**
3. **Load unpacked** → select this folder (`tools/rapido-capture-extension`)

## Use

1. Log in to Vaahanam (Swagger) and open:
   `http://localhost:8080/link/rapido?token=YOUR_VAAHANAM_JWT`
2. Click **Open Rapido** and log in with OTP on Rapido
3. Search any pickup/drop once (loads live fare headers)
4. Link page shows success; use `/journeys/suggest` in Swagger

## How it works

The extension injects a script **on Rapido's origin** (same place DevTools sees requests) and hooks `fetch` / `XHR`. When Rapido sends API calls with your JWT and `x-m` headers, the extension forwards them to Vaahanam.

A normal Vaahanam web page cannot do this — browsers block cross-origin access by design.

## Mobile WebView

Inject `backend/src/main/resources/static/link/rapido/capture.inject.js` when the WebView loads `m.rapido.bike`, and wire `window.VaahanamRapidoBridge.onSessionCaptured` to your native handler (see link page).
