// Thin fetch wrapper over the REST API. Errors keep the ProblemDetail fields (status, code, detail, errors).

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.detail ?? `HTTP ${status}`);
    this.status = status;
    this.code = body?.code;
    this.detail = body?.detail;
    this.errors = body?.errors;
  }
}

async function request(method, path, body) {
  const init = { method, headers: { Accept: 'application/json' } };
  if (body !== undefined) {
    init.headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(body);
  }
  const res = await fetch('/api' + path, init); // a network failure rejects with a TypeError (no status)
  if (res.status === 204) return null;
  const text = await res.text();
  let data = null;
  if (text) {
    try { data = JSON.parse(text); } catch { data = null; }
  }
  if (!res.ok) throw new ApiError(res.status, data);
  return data;
}

/** Builds "?a=1&b=2" skipping empty values. */
export function qs(params = {}) {
  const parts = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`);
  return parts.length ? '?' + parts.join('&') : '';
}

export const api = {
  get: (path, params) => request('GET', path + qs(params)),
  post: (path, body) => request('POST', path, body),
  patch: (path, body) => request('PATCH', path, body ?? {}),
  del: (path) => request('DELETE', path),
};

/** Fetches every page of a paged list (the API caps size at 50). Used for the selects. */
export async function fetchAll(path, params = {}, maxPages = 10) {
  const items = [];
  for (let page = 0; page < maxPages; page++) {
    const res = await api.get(path, { ...params, page, size: 50 });
    items.push(...res.content);
    if (res.last) break;
  }
  return items;
}
