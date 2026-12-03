import axios from 'axios';

const BASE = import.meta.env.VITE_API_URL || 'http://localhost:8080';
let accessToken = null;
let onAuthLost = () => {};
export const setAccessToken = (t) => { accessToken = t; };
export const setAuthLostHandler = (fn) => { onAuthLost = fn; };

export function deviceId() {
  let id = localStorage.getItem('tg_device_id');
  if (!id) {
    id = 'web-' + (crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(16).slice(2) + Date.now());
    localStorage.setItem('tg_device_id', id);
  }
  return id;
}
export const setDeviceId = (id) => localStorage.setItem('tg_device_id', id);

const http = axios.create({ baseURL: BASE, withCredentials: true, timeout: 25000 });

http.interceptors.request.use((cfg) => {
  if (accessToken) cfg.headers.Authorization = `Bearer ${accessToken}`;
  if (!cfg.headers['X-Device-Id']) cfg.headers['X-Device-Id'] = deviceId();
  return cfg;
});

let refreshing = null;
async function doRefresh() {
  const r = await axios.post(BASE + '/api/auth/refresh', null, {
    withCredentials: true,
    headers: { 'X-Requested-With': 'TrustGraph', 'X-Device-Id': deviceId() },
  });
  accessToken = r.data.data.accessToken;
  return r.data.data;
}
export const refreshSession = () => {
  if (!refreshing) refreshing = doRefresh().finally(() => { refreshing = null; });
  return refreshing;
};

http.interceptors.response.use(
  (r) => r,
  async (err) => {
    const o = err.config;
    if (err.response?.status === 401 && o && !o._retry && !o.url.startsWith('/api/auth/')) {
      o._retry = true;
      try {
        await refreshSession();
        o.headers.Authorization = `Bearer ${accessToken}`;
        return http(o);
      } catch {
        accessToken = null;
        onAuthLost();
      }
    }
    return Promise.reject(err);
  },
);

const data = (p) => p.then((r) => r.data.data);
export const api = {
  get: (url, params) => data(http.get(url, { params })),
  post: (url, body, cfg) => data(http.post(url, body, cfg)),
  put: (url, body) => data(http.put(url, body)),
  del: (url) => data(http.delete(url)),
  raw: http,
};

export function errMsg(err, fallback = 'Something went wrong. Please try again.') {
  if (!err.response) return 'Cannot reach the server. Check that the backend is running.';
  const e = err.response.data?.error;
  if (e?.details && typeof e.details === 'object') {
    const first = Object.values(e.details)[0];
    if (first) return `${e.message}: ${first}`;
  }
  return e?.message || fallback;
}
export const errCode = (err) => err.response?.data?.error?.code;
export const errFields = (err) => err.response?.data?.error?.details || {};

export async function loginRequest(email, password) {
  const d = await data(http.post('/api/auth/login', { email, password }));
  accessToken = d.accessToken;
  return d;
}
export async function registerRequest(body) {
  const d = await data(http.post('/api/auth/register', body));
  accessToken = d.accessToken;
  return d;
}
export async function logoutRequest() {
  try { await http.post('/api/auth/logout', null, { headers: { 'X-Requested-With': 'TrustGraph' } }); } catch { /* ignore */ }
  accessToken = null;
}
