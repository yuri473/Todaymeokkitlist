// 공통: Fetch 래퍼(CSRF·JSON·오류 형식 통일)와 i18n 사전
(function () {
  function csrfToken() {
    const meta = document.querySelector('meta[name="_csrf"]');
    if (meta && meta.content) return meta.content;
    const m = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
    return m ? decodeURIComponent(m[1]) : null;
  }

  async function api(method, url, body) {
    const headers = { 'Accept': 'application/json' };
    if (method !== 'GET') {
      const token = csrfToken();
      if (token) headers['X-XSRF-TOKEN'] = token;
    }
    if (body !== undefined && !(body instanceof FormData)) {
      headers['Content-Type'] = 'application/json';
      body = JSON.stringify(body);
    }
    const started = performance.now();
    const res = await fetch(url, { method, headers, body, credentials: 'same-origin', cache: 'no-store' });
    const receivedAt = performance.now();
    const rtt = receivedAt - started;
    const data = res.status === 204 ? null : await res.json().catch(() => null);
    if (!res.ok) {
      const err = new Error((data && data.error && data.error.message) || 'request failed');
      err.status = res.status;
      err.code = data && data.error && data.error.code;
      err.rows = data && data.error && data.error.rows;
      throw err;
    }
    return { data, rtt, receivedAt };
  }

  let dict = {};
  try { dict = JSON.parse(document.getElementById('i18n').textContent || '{}'); } catch (e) { dict = {}; }

  /** t('members', {n: 3}) → "참여 3명" */
  function t(key, vars) {
    let s = dict[key] || key;
    if (vars) for (const k of Object.keys(vars)) s = s.split('{' + k + '}').join(String(vars[k]));
    return s;
  }

  // 앱에서 고른 언어를 독립 미니게임 페이지와 공유 (같은 브라우저에 저장)
  try { if (dict.lang) localStorage.setItem('tmk-lang', dict.lang); } catch (e) { /* 저장 불가 환경 */ }

  window.Api = {
    get: (u) => api('GET', u),
    post: (u, b) => api('POST', u, b),
    put: (u, b) => api('PUT', u, b),
    del: (u) => api('DELETE', u),
  };
  window.t = t;
})();
