const DEFAULT_API = 'http://localhost:8080';

chrome.runtime.onMessage.addListener((message, sender, sendResponse) => {
  if (message.type === 'SET_VAAHANAM_TOKEN') {
    chrome.storage.local.set({
      vaahanamToken: message.token,
      apiBase: message.apiBase || DEFAULT_API,
      journeyId: message.journeyId || null
    });
    sendResponse({ ok: true });
    return true;
  }

  if (message.type === 'RAPIDO_SESSION_CAPTURED') {
    handleCapture(message.session).then(sendResponse).catch((err) => sendResponse({ ok: false, error: err.message }));
    return true;
  }

  if (message.type === 'GET_STATUS') {
    chrome.storage.local.get(['lastLinkStatus', 'lastLinkError']).then(sendResponse);
    return true;
  }
});

async function handleCapture(session) {
  const { vaahanamToken, apiBase, journeyId } = await chrome.storage.local.get([
    'vaahanamToken',
    'apiBase',
    'journeyId'
  ]);
  if (!vaahanamToken) {
    const err = 'Open the Vaahanam session or link page with ?token=YOUR_JWT so the extension receives your token.';
    await chrome.storage.local.set({ lastLinkError: err });
    return { ok: false, error: err };
  }

  const base = apiBase || DEFAULT_API;

  if (journeyId) {
    const res = await fetch(`${base}/api/v1/journeys/${journeyId}/rapido-session-ready`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${vaahanamToken}` }
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      const err = data.detail || data.message || `Session notify failed (${res.status})`;
      await chrome.storage.local.set({ lastLinkError: err });
      return { ok: false, error: err };
    }
    await chrome.storage.local.set({
      lastLinkStatus: { mode: 'session', journeyId },
      lastLinkError: null,
      lastCapturedAt: new Date().toISOString()
    });
    return { ok: true, mode: 'session' };
  }

  const res = await fetch(`${base}/api/v1/providers/rapido/link`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${vaahanamToken}`
    },
    body: JSON.stringify({
      accessToken: session.accessToken,
      rapidoUserId: session.rapidoUserId,
      sessionHeaders: session.sessionHeaders || {}
    })
  });

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const err = data.detail || data.message || `Link failed (${res.status})`;
    await chrome.storage.local.set({ lastLinkError: err, lastLinkStatus: null });
    return { ok: false, error: err };
  }

  await chrome.storage.local.set({
    lastLinkStatus: data,
    lastLinkError: null,
    lastCapturedAt: new Date().toISOString()
  });
  return { ok: true, data };
}
