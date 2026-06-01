const API_ORIGIN = window.location.origin;

function sendToken() {
  const params = new URLSearchParams(window.location.search);
  const fromUrl = params.get('token');
  const fromInput = document.getElementById('vaahanamToken')?.value?.trim();
  const token = fromUrl || fromInput;
  if (!token) return;

  chrome.runtime.sendMessage({
    type: 'SET_VAAHANAM_TOKEN',
    token,
    apiBase: API_ORIGIN
  });
}

sendToken();

window.addEventListener('message', (event) => {
  if (event.source !== window || event.data?.source !== 'vaahanam-link') {
    return;
  }

  if (event.data.type === 'SET_VAAHANAM_TOKEN') {
    chrome.runtime.sendMessage({
      type: 'SET_VAAHANAM_TOKEN',
      token: event.data.token,
      apiBase: API_ORIGIN
    }, () => {
      window.postMessage({
        source: 'vaahanam-extension',
        type: 'EXTENSION_PONG',
        ok: !chrome.runtime.lastError
      }, '*');
    });
    return;
  }

  if (event.data.type === 'GET_STATUS') {
    chrome.runtime.sendMessage({ type: 'GET_STATUS' }, (res) => {
      window.postMessage({
        source: 'vaahanam-extension',
        type: 'STATUS',
        payload: res,
        error: chrome.runtime.lastError?.message || null
      }, '*');
    });
  }
});

// Notify page that extension bridge is alive
window.postMessage({ source: 'vaahanam-extension', type: 'BRIDGE_READY' }, '*');
