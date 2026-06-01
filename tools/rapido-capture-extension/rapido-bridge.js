const CAPTURE_EVENT = 'vaahanam-rapido-session';

window.addEventListener(CAPTURE_EVENT, (event) => {
  const session = event.detail;
  if (!session) return;
  chrome.runtime.sendMessage({
    type: 'RAPIDO_SESSION_CAPTURED',
    session: {
      accessToken: session.accessToken,
      rapidoUserId: session.rapidoUserId,
      sessionHeaders: session.sessionHeaders || {}
    }
  });
});
