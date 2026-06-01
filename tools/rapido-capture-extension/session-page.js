const API_ORIGIN = window.location.origin;

function bootstrap() {
  const params = new URLSearchParams(window.location.search);
  const token = params.get('token') || document.getElementById('vaahanamToken')?.value?.trim();
  const journeyId = params.get('journeyId');
  if (!token) return;

  chrome.runtime.sendMessage({
    type: 'SET_VAAHANAM_TOKEN',
    token,
    apiBase: API_ORIGIN,
    journeyId: journeyId || null
  });
}

bootstrap();

document.getElementById('vaahanamToken')?.addEventListener('change', bootstrap);

window.postMessage({ source: 'vaahanam-extension', type: 'BRIDGE_READY' }, '*');
