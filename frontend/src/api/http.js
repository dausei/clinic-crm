// Low-level HTTP client. The only place that knows about fetch, tokens and error shapes.
// UI components never call fetch directly; they use the service modules in this folder.

const BASE = '/api';
const STORAGE_KEY = 'clinic.tokens';

export class ApiError extends Error {
  constructor(status, message, fieldErrors) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors || {};
  }
}

export const tokenStore = {
  get() {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_KEY)) || null;
    } catch {
      return null;
    }
  },
  set(tokens) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ accessToken: tokens.accessToken, refreshToken: tokens.refreshToken }));
  },
  clear() {
    localStorage.removeItem(STORAGE_KEY);
  },
};

function buildUrl(path, query) {
  const params = new URLSearchParams();
  Object.entries(query || {}).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return;
    if (Array.isArray(value)) value.forEach((v) => params.append(key, v));
    else params.append(key, value);
  });
  const qs = params.toString();
  return `${BASE}${path}${qs ? `?${qs}` : ''}`;
}

async function parse(res) {
  if (res.status === 204) return null;
  const text = await res.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

async function raw(path, { method = 'GET', body, query, token } = {}) {
  let res;
  try {
    res = await fetch(buildUrl(path, query), {
      method,
      headers: {
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, 'Нет связи с сервером. Проверьте подключение к интернету.');
  }
  const data = await parse(res);
  if (!res.ok) throw new ApiError(res.status, data?.message || `Ошибка ${res.status}`, data?.fieldErrors);
  return data;
}

let refreshing = null;

/** One refresh at a time: parallel 401s share the same promise (refresh tokens are single-use). */
function refreshTokens() {
  if (!refreshing) {
    const current = tokenStore.get();
    refreshing = raw('/auth/refresh', { method: 'POST', body: { refreshToken: current?.refreshToken } })
      .then((data) => {
        tokenStore.set(data);
        return data.accessToken;
      })
      .catch((err) => {
        tokenStore.clear();
        window.dispatchEvent(new Event('auth:expired'));
        throw err;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

/** Authenticated request: attaches the access token and transparently refreshes it once on 401. */
export async function request(path, options = {}) {
  const tokens = tokenStore.get();
  if (!tokens) throw new ApiError(401, 'Требуется вход в систему');
  try {
    return await raw(path, { ...options, token: tokens.accessToken });
  } catch (err) {
    if (err.status !== 401 || !tokens.refreshToken) throw err;
    const fresh = await refreshTokens();
    return raw(path, { ...options, token: fresh });
  }
}

/** Request without credentials (login, signup, public guest endpoints). */
export function publicRequest(path, options = {}) {
  return raw(path, options);
}
