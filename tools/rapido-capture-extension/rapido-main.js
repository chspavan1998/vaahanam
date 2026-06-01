/**
 * Runs on https://m.rapido.bike (MAIN world).
 * Hooks fetch/XHR, fetches fares in-page, and signals Vaahanam session UI via postMessage.
 */
(function () {
  if (window.__vaahanamRapidoCaptureInstalled) {
    return;
  }
  window.__vaahanamRapidoCaptureInstalled = true;

  const SESSION_HEADER_KEYS = ['x-m', 'x-pm', 'x-km', 'x-ekref'];
  const CAPTURE_EVENT = 'vaahanam-rapido-session';
  const RAPIDO_ORIGIN = 'https://m.rapido.bike';
  let lastSession = null;

  function padBase64(value) {
    const mod = value.length % 4;
    return mod === 0 ? value : value + '='.repeat(4 - mod);
  }

  function userIdFromJwt(token) {
    try {
      const parts = token.split('.');
      if (parts.length < 2) return null;
      const json = atob(padBase64(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
      const payload = JSON.parse(json);
      return payload._id || payload.userId || null;
    } catch (e) {
      return null;
    }
  }

  function normalizeHeaders(input) {
    const out = {};
    if (!input) return out;
    if (input instanceof Headers) {
      input.forEach((v, k) => { out[k.toLowerCase()] = v; });
      return out;
    }
    if (Array.isArray(input)) {
      input.forEach(([k, v]) => { out[String(k).toLowerCase()] = v; });
      return out;
    }
    Object.keys(input).forEach((k) => { out[k.toLowerCase()] = input[k]; });
    return out;
  }

  function buildSession(headers) {
    const h = normalizeHeaders(headers);
    let auth = h.authorization || '';
    if (!auth || auth === 'Bearer' || auth === 'Bearer ') {
      return null;
    }
    const accessToken = auth.startsWith('Bearer ') ? auth.slice(7).trim() : auth.trim();
    if (!accessToken || accessToken.length < 20) {
      return null;
    }

    const sessionHeaders = {};
    SESSION_HEADER_KEYS.forEach((key) => {
      if (h[key]) sessionHeaders[key] = h[key];
    });

    let rapidoUserId = null;
    if (h['x-consumer-username']) {
      rapidoUserId = h['x-consumer-username'].replace(/:$/, '').trim();
    }
    if (!rapidoUserId && h.user) {
      try {
        const user = JSON.parse(h.user);
        rapidoUserId = user._id || user.userId;
      } catch (e) { /* ignore */ }
    }
    if (!rapidoUserId) {
      rapidoUserId = userIdFromJwt(accessToken);
    }
    if (!rapidoUserId) {
      return null;
    }

    return { accessToken, rapidoUserId, sessionHeaders };
  }

  function notifyOpener(type, detail) {
    const payload = { source: 'vaahanam-rapido', type, detail };
    if (window.opener && !window.opener.closed) {
      window.opener.postMessage(payload, '*');
    }
    if (window.parent && window.parent !== window) {
      window.parent.postMessage(payload, '*');
    }
  }

  function publish(session) {
    if (!session) return;
    const hasAntiBot = SESSION_HEADER_KEYS.some((k) => session.sessionHeaders[k]);
    const isAuth = session.accessToken && session.rapidoUserId;
    if (!isAuth) return;
    if (!hasAntiBot && !session._fromAuth) return;

    lastSession = {
      accessToken: session.accessToken,
      rapidoUserId: session.rapidoUserId,
      sessionHeaders: Object.assign({}, session.sessionHeaders || {})
    };

    window.dispatchEvent(new CustomEvent(CAPTURE_EVENT, { detail: lastSession }));
    notifyOpener('SESSION_READY', { rapidoUserId: lastSession.rapidoUserId });

    if (window.VaahanamRapidoBridge && typeof window.VaahanamRapidoBridge.onSessionCaptured === 'function') {
      window.VaahanamRapidoBridge.onSessionCaptured(lastSession);
    }
  }

  function sessionFromAuthResponse(body) {
    const token = body.token || body.accessToken || body.jwt
        || (body.data && (body.data.token || body.data.accessToken || body.data.jwt));
    if (!token) return null;
    const rapidoUserId = userIdFromJwt(token)
        || body._id || body.userId
        || (body.data && (body.data._id || body.data.userId));
    if (!rapidoUserId) return null;
    return { accessToken: token, rapidoUserId, sessionHeaders: {}, _fromAuth: true };
  }

  function inspectHeaders(headers, fromAuth) {
    const session = buildSession(headers);
    if (session) {
      if (fromAuth) session._fromAuth = true;
      publish(session);
    }
  }

  function inspectUrl(url) {
    return typeof url === 'string' && url.includes('rapido.bike');
  }

  function locationPayload(lat, lng, label) {
    const name = label || 'Location';
    return { lat, lng, displayName: name, address: name };
  }

  function parseFareResponse(body) {
    const quotes = body?.data?.quotes
        || body?.quotes
        || body?.data?.services
        || body?.data?.fareEstimates
        || body?.data?.estimate?.quotes
        || [];
    if (!Array.isArray(quotes) || quotes.length === 0) {
      return null;
    }
    let cheapest = null;
    quotes.forEach((q) => {
      const amount = q.amount ?? q.fare ?? q.price ?? q.finalFare ?? q.estimatedFare
          ?? q.fare?.amount;
      if (amount == null) return;
      const num = Number(amount);
      if (!cheapest || num < cheapest.amount) {
        cheapest = {
          amount: num,
          serviceType: q.serviceType || q.type || q.name || 'RIDE',
          etaMinutes: q.eta || q.etaInMin || q.duration || 0
        };
      }
    });
    return cheapest;
  }

  async function fetchFareEstimate(pickup, drop) {
    if (!lastSession) {
      throw new Error('Rapido session not ready — log in on Rapido first');
    }
    const pickupLabel = pickup.label || 'Pickup';
    const dropLabel = drop.label || 'Drop';
    const headers = {
      'Content-Type': 'application/json',
      appid: '2',
      appversion: '230',
      'channel-name': 'pwa',
      'channel-entity': 'customer',
      'channel-host': 'browser',
      Accept: 'application/json, text/plain, */*',
      authorization: 'Bearer ' + lastSession.accessToken,
      'x-consumer-username': lastSession.rapidoUserId + ':',
      user: JSON.stringify({ _id: lastSession.rapidoUserId }),
      latitude: String(drop.lat),
      longitude: String(drop.lng)
    };
    SESSION_HEADER_KEYS.forEach((key) => {
      if (lastSession.sessionHeaders[key]) {
        headers[key] = lastSession.sessionHeaders[key];
      }
    });

    const response = await fetch(RAPIDO_ORIGIN + '/pwa/api/pricing/getFareEstimate', {
      method: 'POST',
      headers,
      credentials: 'include',
      body: JSON.stringify({
        pickupLocation: locationPayload(pickup.lat, pickup.lng, pickupLabel),
        dropLocation: locationPayload(drop.lat, drop.lng, dropLabel),
        paymentType: 'cash',
        couponCode: '',
        customer: lastSession.rapidoUserId
      })
    });

    if (!response.ok) {
      throw new Error('Rapido fare request failed (' + response.status + ')');
    }
    const body = await response.json();
    const fare = parseFareResponse(body);
    if (!fare) {
      throw new Error('No Rapido quotes — try searching a route once on Rapido');
    }
    return fare;
  }

  window.addEventListener('message', async (event) => {
    if (!event.data || event.data.source !== 'vaahanam-session') return;
    if (event.data.type === 'FETCH_FARE' && event.data.requestId) {
      try {
        const fare = await fetchFareEstimate(event.data.pickup, event.data.drop);
        notifyOpener('FARE_RESULT', {
          requestId: event.data.requestId,
          ok: true,
          fareLow: fare.amount,
          fareHigh: fare.amount,
          exact: true,
          vehicleClass: fare.serviceType,
          etaMinutes: fare.etaMinutes
        });
      } catch (err) {
        notifyOpener('FARE_RESULT', {
          requestId: event.data.requestId,
          ok: false,
          error: err.message || String(err)
        });
      }
    }
  });

  const originalFetch = window.fetch;
  window.fetch = function (input, init) {
    let url = typeof input === 'string' ? input : (input && input.url);
    try {
      if (inspectUrl(url)) {
        const headers = (init && init.headers) || (input && input.headers);
        inspectHeaders(headers, url.includes('/auth/'));
      }
    } catch (e) { /* ignore */ }

    return originalFetch.apply(this, arguments).then(function (response) {
      try {
        if (url && url.includes('/auth/verifyOtp') && response.ok) {
          const clone = response.clone();
          clone.json().then(function (body) {
            publish(sessionFromAuthResponse(body));
          }).catch(function () { /* ignore */ });
        }
      } catch (e) { /* ignore */ }
      return response;
    });
  };

  const XhrOpen = XMLHttpRequest.prototype.open;
  const XhrSetHeader = XMLHttpRequest.prototype.setRequestHeader;
  const XhrSend = XMLHttpRequest.prototype.send;

  XMLHttpRequest.prototype.open = function (method, url) {
    this.__vaahanamUrl = url;
    this.__vaahanamHeaders = {};
    return XhrOpen.apply(this, arguments);
  };

  XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
    if (!this.__vaahanamHeaders) this.__vaahanamHeaders = {};
    this.__vaahanamHeaders[name.toLowerCase()] = value;
    return XhrSetHeader.apply(this, arguments);
  };

  XMLHttpRequest.prototype.send = function () {
    try {
      if (inspectUrl(this.__vaahanamUrl)) {
        inspectHeaders(this.__vaahanamHeaders, String(this.__vaahanamUrl).includes('/auth/'));
      }
    } catch (e) { /* ignore */ }
    return XhrSend.apply(this, arguments);
  };

  window.VaahanamRapidoBridge = window.VaahanamRapidoBridge || {};
  window.VaahanamRapidoBridge.fetchFareEstimate = fetchFareEstimate;
  window.VaahanamRapidoBridge.onSessionCaptured = window.VaahanamRapidoBridge.onSessionCaptured;

  console.info('[Vaahanam] Rapido session hook installed');
})();
