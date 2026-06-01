(function () {
  const params = new URLSearchParams(window.location.search);
  const journeyId = params.get('journeyId');
  let token = params.get('token') || document.getElementById('vaahanamToken')?.value?.trim();
  const apiBase = window.location.origin;

  const statusEl = document.getElementById('status');
  const actionEl = document.getElementById('action');
  const legsEl = document.getElementById('legs');
  const logEl = document.getElementById('log');

  let rapidoWindow = null;
  let pollTimer = null;
  let manifest = null;
  let fareRequestId = 0;
  let pendingFareRequestId = null;

  function log(msg) {
    if (!logEl) return;
    const line = document.createElement('div');
    line.textContent = new Date().toLocaleTimeString() + ' — ' + msg;
    logEl.prepend(line);
  }

  function setStatus(text, kind) {
    if (!statusEl) return;
    statusEl.textContent = text;
    statusEl.className = 'status ' + (kind || 'wait');
  }

  function authHeaders() {
    return {
      'Content-Type': 'application/json',
      Authorization: 'Bearer ' + token
    };
  }

  async function api(path, options) {
    const res = await fetch(apiBase + path, Object.assign({ headers: authHeaders() }, options || {}));
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.detail || data.message || res.statusText);
    }
    return data;
  }

  function renderLegs(m) {
    if (!legsEl || !m) return;
    legsEl.innerHTML = m.legs.map((leg) => {
      const state = leg.legState;
      const fare = leg.fare != null ? '₹' + leg.fare : '—';
      const auto = leg.automationEligible ? 'auto' : 'manual';
      return '<li><strong>Leg ' + leg.seq + '</strong> ' + leg.mode + ' · ' + state
          + ' · ' + fare + ' · ' + auto + '</li>';
    }).join('');
  }

  function renderManifest(m) {
    manifest = m;
    renderLegs(m);
    if (actionEl) {
      actionEl.textContent = m.currentAction || '—';
    }
    setStatus(
        'Plan: ' + m.planType + ' · Rapido ready: ' + (m.rapidoSessionReady ? 'yes' : 'no')
            + ' · First ride done: ' + (m.firstRideBooked ? 'yes' : 'no'),
        m.currentAction === 'JOURNEY_COMPLETE' ? 'ok' : 'wait'
    );
  }

  function openRapido(url) {
    if (rapidoWindow && !rapidoWindow.closed) {
      rapidoWindow.location.href = url;
      rapidoWindow.focus();
      return rapidoWindow;
    }
    rapidoWindow = window.open(url, 'vaahanam_rapido', 'noopener,noreferrer');
    return rapidoWindow;
  }

  function postToRapido(message) {
    if (!rapidoWindow || rapidoWindow.closed) {
      openRapido('https://m.rapido.bike/home');
    }
    if (rapidoWindow && !rapidoWindow.closed) {
      rapidoWindow.postMessage(Object.assign({ source: 'vaahanam-session' }, message), '*');
    }
  }

  async function refreshManifest() {
    if (!journeyId || !token) return null;
    const m = await api('/api/v1/journeys/' + journeyId + '/automation');
    renderManifest(m);
    return m;
  }

  async function markRapidoReady() {
    await api('/api/v1/journeys/' + journeyId + '/rapido-session-ready', { method: 'POST' });
    log('Rapido session marked ready');
    return refreshManifest();
  }

  async function submitClientQuote(legId, fare) {
    await api('/api/v1/journeys/legs/' + legId + '/client-quote', {
      method: 'POST',
      body: JSON.stringify({
        fareLow: fare.fareLow,
        fareHigh: fare.fareHigh != null ? fare.fareHigh : fare.fareLow,
        exact: fare.exact !== false,
        serviceType: fare.vehicleClass || fare.serviceType || 'ECONOMY'
      })
    });
    log('Posted live fare for leg ' + legId);
    return refreshManifest();
  }

  async function requestRapidoFare(activeLeg) {
    const requestId = 'fare-' + (++fareRequestId);
    pendingFareRequestId = requestId;
    log('Fetching Rapido fare for leg ' + activeLeg.seq + '…');
    postToRapido({
      type: 'FETCH_FARE',
      requestId,
      pickup: {
        lat: activeLeg.fromLat,
        lng: activeLeg.fromLng,
        label: activeLeg.pickupLabel || 'Pickup'
      },
      drop: {
        lat: activeLeg.toLat,
        lng: activeLeg.toLng,
        label: activeLeg.dropLabel || 'Drop'
      }
    });
  }

  async function handoffLeg(legId) {
    await api('/api/v1/journeys/legs/' + legId + '/handoff', { method: 'POST' });
    return refreshManifest();
  }

  async function completeLeg(legId) {
    await api('/api/v1/journeys/legs/' + legId + '/complete', { method: 'POST' });
    log('Leg completed');
    return refreshManifest();
  }

  async function runAutomationStep(m) {
    const action = m.currentAction;
    const leg = m.activeLeg;

    if (action === 'WAIT_RAPIDO_LOGIN') {
      openRapido(m.rapidoHomeUrl || 'https://m.rapido.bike/home');
      setStatus('Log in on Rapido (OTP). Extension or WebView inject required.', 'wait');
      return;
    }

    if (action === 'FETCH_RAPIDO_QUOTE' && leg) {
      if (pendingFareRequestId) return;
      await requestRapidoFare(leg);
      return;
    }

    if (action === 'OPEN_RAPIDO_BOOKING' && leg) {
      const updated = await handoffLeg(leg.legId);
      const url = updated.activeLeg?.handoffUrl || leg.handoffUrl;
      openRapido(url || m.rapidoHomeUrl);
      if (leg.automationEligible && m.firstRideBooked) {
        setStatus('Automated leg — confirm booking in Rapido, then mark complete.', 'wait');
      } else {
        setStatus('Book this ride in Rapido, then click “Leg complete”.', 'wait');
      }
      return;
    }

    if (action === 'OPEN_METRO' && leg) {
      setStatus('Take metro between legs, then mark leg complete.', 'wait');
      return;
    }

    if (action === 'JOURNEY_COMPLETE') {
      setStatus('Journey complete.', 'ok');
      if (pollTimer) clearInterval(pollTimer);
    }
  }

  window.addEventListener('message', async (event) => {
    if (!event.data || event.data.source !== 'vaahanam-rapido') return;

    if (event.data.type === 'SESSION_READY') {
      log('Rapido login detected');
      try {
        const m = await markRapidoReady();
        await runAutomationStep(m);
      } catch (err) {
        log('Error: ' + err.message);
      }
      return;
    }

    if (event.data.type === 'FARE_RESULT') {
      const detail = event.data.detail || {};
      if (detail.requestId !== pendingFareRequestId) return;
      pendingFareRequestId = null;

      if (!detail.ok) {
        log('Fare error: ' + detail.error);
        setStatus(detail.error, 'err');
        return;
      }

      const activeLeg = manifest?.activeLeg;
      if (!activeLeg) return;
      try {
        const m = await submitClientQuote(activeLeg.legId, detail);
        await runAutomationStep(m);
      } catch (err) {
        log('Error: ' + err.message);
      }
    }
  });

  document.getElementById('btnOpenRapido')?.addEventListener('click', () => {
    openRapido('https://m.rapido.bike/home');
  });

  document.getElementById('btnRefresh')?.addEventListener('click', async () => {
    try {
      const m = await refreshManifest();
      await runAutomationStep(m);
    } catch (err) {
      setStatus(err.message, 'err');
    }
  });

  document.getElementById('btnRapidoReady')?.addEventListener('click', async () => {
    try {
      const m = await markRapidoReady();
      await runAutomationStep(m);
    } catch (err) {
      setStatus(err.message, 'err');
    }
  });

  document.getElementById('btnLegComplete')?.addEventListener('click', async () => {
    const legId = manifest?.activeLeg?.legId;
    if (!legId) return;
    try {
      const m = await completeLeg(legId);
      await runAutomationStep(m);
    } catch (err) {
      setStatus(err.message, 'err');
    }
  });

  document.getElementById('vaahanamToken')?.addEventListener('change', () => {
    token = document.getElementById('vaahanamToken').value.trim();
    if (window.chrome?.runtime?.sendMessage) {
      chrome.runtime.sendMessage({
        type: 'SET_VAAHANAM_TOKEN',
        token,
        apiBase,
        journeyId
      });
    }
  });

  async function init() {
    if (!journeyId) {
      setStatus('Missing journeyId in URL', 'err');
      return;
    }
    if (!token) {
      setStatus('Add Vaahanam JWT (?token= or field below)', 'err');
      return;
    }

    if (window.chrome?.runtime?.sendMessage) {
      chrome.runtime.sendMessage({
        type: 'SET_VAAHANAM_TOKEN',
        token,
        apiBase,
        journeyId
      });
    }

    try {
      const m = await refreshManifest();
      await runAutomationStep(m);
      pollTimer = setInterval(async () => {
        try {
          const latest = await refreshManifest();
          if (latest.currentAction !== manifest?.currentAction) {
            await runAutomationStep(latest);
          }
        } catch (e) { /* ignore poll errors */ }
      }, 4000);
    } catch (err) {
      setStatus(err.message, 'err');
    }
  }

  init();
})();
