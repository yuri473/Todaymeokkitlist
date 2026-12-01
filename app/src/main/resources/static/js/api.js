// Fetch 래퍼: CSRF 헤더 자동 첨부, 오류 응답을 {error:{...}} 형태로 통일
(function () {
  function csrfToken() {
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
    const res = await fetch(url, { method, headers, body, credentials: 'same-origin' });
    const data = res.status === 204 ? null : await res.json().catch(() => null);
    if (!res.ok) throw Object.assign(new Error('api'), { status: res.status, data });
    return data;
  }

  window.Api = {
    get: (u) => api('GET', u),
    post: (u, b) => api('POST', u, b),
    put: (u, b) => api('PUT', u, b),
    del: (u) => api('DELETE', u),
  };
})();
