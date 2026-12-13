/* api.js — Centralized API layer
 * Base: http://localhost:8080 (same-origin when served by Spring Boot)
 * Contract: camelCase, YYYY-MM-DD, application/json
 * Real backend data only — no sample-data fallbacks.
 */

export const API_BASE = ''; // same-origin (Spring Boot serves static); fallback to '' so http://localhost:8080 works in both dev/prod

// Explicit base for fetch when running via file:// or different port — use location.origin if http, else localhost:8080
function getBaseUrl() {
  try {
    if (typeof window !== 'undefined' && window.location && window.location.protocol.startsWith('http')) {
      return window.location.origin;
    }
  } catch {}
  return 'http://localhost:8080';
}
export function baseUrl() { return getBaseUrl(); }

// ---------- Helpers ----------
export function tomorrowISO() {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  return d.toISOString().slice(0,10);
}
export function todayISO() {
  return new Date().toISOString().slice(0,10);
}
export function formatDate(iso) {
  if (!iso) return '—';
  try {
    const d = new Date(iso + 'T12:00:00');
    return d.toLocaleDateString('en-JP', { month: 'short', day: 'numeric', year: 'numeric' });
  } catch { return iso; }
}
export function formatYen(n) {
  if (n == null || isNaN(n)) return '—';
  return '¥' + Number(n).toLocaleString('ja-JP');
}

// Core fetch wrapper
async function apiFetch(path, opts = {}) {
  const url = `${getBaseUrl()}${path}`;
  const headers = { 'Content-Type': 'application/json', ...(opts.headers||{}) };
  const res = await fetch(url, { ...opts, headers });
  return res;
}

async function parseJsonSafe(res) {
  const text = await res.text();
  if (!text) return null;
  try { return JSON.parse(text); } catch { return text; }
}

export function httpErrorMessage(status, body) {
  if (status === 0) return 'Network error — backend unreachable.';
  if (status === 404) return 'Not found (404). This endpoint may not be implemented yet.';
  if (status === 400) return body?.message || body?.error || 'Bad request (400). Check your input.';
  if (status === 409) return body?.message || 'Conflict (409).';
  if (status >= 500) return 'Server error. Please try again later.';
  return body?.message || body?.error || `Request failed (${status}).`;
}

// ---------- Backend Availability ----------
export async function checkBackend() {
  // Lightweight probe: try known endpoints, fall back to /hello
  const probes = ['/api/bentos', '/hello'];
  for (const p of probes) {
    try {
      const r = await apiFetch(p, { method: 'GET' });
      // 200 or 401/403 still means server is up
      if (r.status < 500) return { ok: true, status: r.status, path: p };
    } catch (e) {
      // network failure
      console.warn('[api] backend probe failed for', p, e);
    }
  }
  return { ok: false, status: 0, path: null };
}

// ---------- BENTO ----------
export async function getBentos() {
  const res = await apiFetch('/api/bentos', { method: 'GET' });
  if (!res.ok) {
    const body = await parseJsonSafe(res);
    throw { status: res.status, body, message: httpErrorMessage(res.status, body) };
  }
  const data = await parseJsonSafe(res);
  return Array.isArray(data) ? data : (data?.content ?? data ?? []);
}
export async function getBento(id) {
  const res = await apiFetch(`/api/bentos/${id}`, { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
export async function createBento(payload) {
  const res = await apiFetch('/api/bentos', { method: 'POST', body: JSON.stringify(payload) });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
export async function updateBento(id, payload) {
  const res = await apiFetch(`/api/bentos/${id}`, { method: 'PUT', body: JSON.stringify(payload) });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
export async function deleteBento(id) {
  const res = await apiFetch(`/api/bentos/${id}`, { method: 'DELETE' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return true;
}

// ---------- SALES ----------
export async function getSales(params = {}) {
  const qs = new URLSearchParams(params).toString();
  const path = qs ? `/api/sales?${qs}` : '/api/sales';
  const res = await apiFetch(path, { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  const data = await parseJsonSafe(res);
  return Array.isArray(data) ? data : (data?.content ?? data ?? []);
}
export async function getSalesSummary() {
  const res = await apiFetch('/api/sales/summary', { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
export async function createSale(payload) {
  const res = await apiFetch('/api/sales', { method: 'POST', body: JSON.stringify(payload) });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}

// ---------- INTERACTIONS ----------
export async function getInteractions(params = {}) {
  const qs = new URLSearchParams(params).toString();
  const path = qs ? `/api/interactions?${qs}` : '/api/interactions';
  const res = await apiFetch(path, { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  const data = await parseJsonSafe(res);
  return Array.isArray(data) ? data : (data?.content ?? data ?? []);
}
export async function createInteraction(payload) {
  const res = await apiFetch('/api/interactions', { method: 'POST', body: JSON.stringify(payload) });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}

// ---------- PREDICTIONS ----------
export async function generatePrediction(predictionDate) {
  const res = await apiFetch('/api/predictions/generate', { method: 'POST', body: JSON.stringify({ predictionDate }) });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
export async function getPredictions() {
  const res = await apiFetch('/api/predictions', { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  const data = await parseJsonSafe(res);
  return Array.isArray(data) ? data : (data?.content ?? data ?? []);
}
export async function getLatestPrediction() {
  const res = await apiFetch('/api/predictions/latest', { method: 'GET' });
  if (!res.ok) { const body = await parseJsonSafe(res); throw { status: res.status, body, message: httpErrorMessage(res.status, body) }; }
  return await parseJsonSafe(res);
}
