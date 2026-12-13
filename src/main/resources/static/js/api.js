/* api.js — Centralized API layer + Demo Mode
 * Base: http://localhost:8080
 * Contract: camelCase, YYYY-MM-DD, application/json
 * Never silently replace failed real requests with mock data.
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

// ---------- Demo Mode ----------
const DEMO_KEY = 'bentoflow_demo_mode';
let _demoMode = (() => {
  try { return localStorage.getItem(DEMO_KEY) === '1'; } catch { return false; }
})();

export function isDemoMode() { return _demoMode; }
export function setDemoMode(on) {
  _demoMode = !!on;
  try { localStorage.setItem(DEMO_KEY, _demoMode ? '1' : '0'); } catch {}
  document.dispatchEvent(new CustomEvent('demoModeChanged', { detail: { enabled: _demoMode }}));
}

// ---------- Demo / Sample Data (clearly labeled, never auto-substituted) ----------
export const DEMO_BENTOS = [
  { id: 1, name: 'Chicken Teriyaki Bento', description: 'Grilled chicken glazed with teriyaki, rice & pickles', price: 680, category: 'Chicken', active: true },
  { id: 2, name: 'Salmon Shio Bento', description: 'Salt-grilled salmon with seasonal vegetables', price: 820, category: 'Fish', active: true },
  { id: 3, name: 'Beef Sukiyaki Bento', description: 'Tender beef, tofu and vegetables in sweet broth', price: 890, category: 'Beef', active: true },
  { id: 4, name: 'Veggie Tempura Bento', description: 'Crispy tempura vegetables with dipping sauce', price: 620, category: 'Vegetarian', active: true },
  { id: 5, name: 'Pork Katsu Bento', description: 'Crispy pork cutlet with cabbage and miso', price: 750, category: 'Pork', active: true },
  { id: 6, name: 'Seasonal Sakura Bento', description: 'Limited spring edition with sakura rice', price: 950, category: 'Seasonal', active: false },
];

function daysAgo(n) {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return d.toISOString().slice(0,10);
}

export const DEMO_SALES = (() => {
  const out = [];
  let id = 1;
  // 7 days, multiple bentos per day
  for (let ago = 6; ago >= 0; ago--) {
    const date = daysAgo(ago);
    for (const b of DEMO_BENTOS.slice(0,4)) {
      const produced = 40 + Math.floor(Math.random()*30) + (ago % 2 ? 5 : 0);
      const sold = Math.floor(produced * (0.72 + Math.random()*0.22));
      const wasted = Math.max(0, produced - sold - Math.floor(Math.random()*3));
      out.push({ id: id++, bentoId: b.id, date, quantityProduced: produced, quantitySold: sold, quantityWasted: wasted, discountApplied: ago===0 && Math.random()>.6 ? 10 : 0 });
    }
  }
  return out;
})();

export const DEMO_INTERACTIONS = (() => {
  const out = [];
  let id = 1;
  for (let ago = 6; ago >=0; ago--) {
    const date = daysAgo(ago);
    for (const b of DEMO_BENTOS.slice(0,3)) {
      out.push({ id: id++, bentoId: b.id, date, pickups: 12 + Math.floor(Math.random()*22), returns: 2 + Math.floor(Math.random()*8), relocations: Math.floor(Math.random()*5) });
    }
  }
  return out;
})();

export function demoPredictionsFor(dateStr) {
  const preds = DEMO_BENTOS.filter(b=>b.active).map(b => {
    const base = 30 + Math.floor(Math.random()*30);
    const prod = base + Math.floor(Math.random()*6);
    return { bentoId: b.id, bentoName: b.name, predictedDemand: base, recommendedProduction: prod, estimatedWaste: Math.max(0, prod - base) };
  });
  return { predictionDate: dateStr, predictions: preds };
}

export const DEMO_PREDICTION_HISTORY = [
  { predictionDate: daysAgo(1), predictions: DEMO_BENTOS.filter(b=>b.active).map(b => ({ bentoId: b.id, bentoName: b.name, predictedDemand: 32 + Math.floor(Math.random()*18), recommendedProduction: 36 + Math.floor(Math.random()*10), estimatedWaste: 2+Math.floor(Math.random()*4)}))},
  { predictionDate: daysAgo(2), predictions: DEMO_BENTOS.filter(b=>b.active).map(b => ({ bentoId: b.id, bentoName: b.name, predictedDemand: 28 + Math.floor(Math.random()*20), recommendedProduction: 33 + Math.floor(Math.random()*10), estimatedWaste: 1+Math.floor(Math.random()*5)}))},
];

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
