/* app.js — App init, navigation, global state, shared UI helpers */
import * as API from './api.js';
import { initDashboard, refreshDashboard } from './dashboard.js';
import { initBentos, loadBentos } from './bentos.js';
import { initSales, loadSales } from './sales.js';
import { initInteractions, loadInteractions } from './interactions.js';
import { initPredictions, loadPredictionHistory, loadLatestPrediction } from './predictions.js';

// ---------- Global State ----------
export const State = {
  bentos: [],
  sales: [],
  interactions: [],
  latestPrediction: null,
  predictionHistory: [],
  backendOk: null, // null=checking, true/false
};

// ---------- DOM ----------
const pageTitle = document.getElementById('pageTitle');
const pageSubtitle = document.getElementById('pageSubtitle');
const currentDateText = document.getElementById('currentDateText');
const apiDot = document.getElementById('apiDot');
const apiStatusText = document.getElementById('apiStatusText');
const demoToggle = document.getElementById('demoModeToggle');
const sidebar = document.getElementById('sidebar');
const sidebarOverlay = document.getElementById('sidebarOverlay');
const sidebarToggle = document.getElementById('sidebarToggle');
const sidebarClose = document.getElementById('sidebarClose');
const refreshAllBtn = document.getElementById('refreshAllBtn');

const VIEW_META = {
  dashboard: { title: 'Dashboard', subtitle: 'Today’s performance at a glance — waste, demand and tomorrow’s forecast.' },
  bentos: { title: 'Bento Management', subtitle: 'Create, update and curate your bento catalog. Prices in Japanese yen (¥).' },
  sales: { title: 'Sales Management', subtitle: 'Record daily production, sales and waste. Sold + wasted must not exceed produced.' },
  interactions: { title: 'Customer Interactions', subtitle: 'Manually log pickups, returns and relocations — behavioural signals for the demand model.' },
  predictions: { title: 'Demand Predictions', subtitle: 'Forecast tomorrow’s demand and keep a history of every prediction run.' },
};

// ---------- Navigation ----------
function setActiveView(view) {
  // nav items
  document.querySelectorAll('.nav-item').forEach(btn => {
    btn.classList.toggle('is-active', btn.dataset.view === view);
  });
  // sections
  document.querySelectorAll('.view').forEach(el => {
    el.classList.toggle('is-visible', el.id === `view-${view}`);
  });
  const meta = VIEW_META[view] || VIEW_META.dashboard;
  pageTitle.textContent = meta.title;
  pageSubtitle.textContent = meta.subtitle;
  closeSidebar();
  // persist
  try { localStorage.setItem('bentoflow_view', view); } catch {}
  // refresh lucide icons for newly visible view
  if (window.lucide) lucide.createIcons();
}

function openSidebar() {
  sidebar.classList.add('is-open');
  sidebarOverlay.classList.add('is-open');
  sidebarOverlay.setAttribute('aria-hidden', 'false');
}
function closeSidebar() {
  sidebar.classList.remove('is-open');
  sidebarOverlay.classList.remove('is-open');
  sidebarOverlay.setAttribute('aria-hidden', 'true');
}

// ---------- Toast / Notifications ----------
export function toast(message, type = 'info', timeout = 3200) {
  const container = document.getElementById('toastContainer');
  if (!container) return;
  const el = document.createElement('div');
  el.className = `toast ${type}`;
  const iconName = type === 'success' ? 'check-circle' : type === 'error' ? 'alert-circle' : 'info';
  el.innerHTML = `<i data-lucide="${iconName}"></i><span>${escapeHtml(message)}</span>`;
  container.appendChild(el);
  if (window.lucide) lucide.createIcons({ el });
  setTimeout(() => {
    el.style.opacity = '0';
    el.style.transform = 'translateY(4px)';
    el.style.transition = 'opacity 180ms, transform 180ms';
    setTimeout(() => el.remove(), 200);
  }, timeout);
}
function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}
export { escapeHtml };

// ---------- Confirm Dialog ----------
let _confirmResolve = null;
export function confirmDialog({ title = 'Confirm action', message = 'Are you sure?', confirmText = 'Yes, continue', danger = false } = {}) {
  const dlg = document.getElementById('confirmDialog');
  document.getElementById('confirmTitle').textContent = title;
  document.getElementById('confirmMessage').textContent = message;
  const yesBtn = document.getElementById('confirmYesBtn');
  yesBtn.textContent = confirmText;
  yesBtn.className = danger ? 'btn btn-danger' : 'btn btn-primary';
  openModal('confirmDialog');
  return new Promise(resolve => { _confirmResolve = resolve; });
}
function resolveConfirm(val) {
  if (_confirmResolve) { _confirmResolve(val); _confirmResolve = null; }
  closeModal('confirmDialog');
}

// ---------- Modal helpers ----------
export function openModal(id) {
  const el = document.getElementById(id);
  if (!el) return;
  el.classList.add('is-open');
  el.setAttribute('aria-hidden', 'false');
  document.body.style.overflow = 'hidden';
  if (window.lucide) lucide.createIcons();
}
export function closeModal(id) {
  const el = document.getElementById(id);
  if (!el) return;
  el.classList.remove('is-open');
  el.setAttribute('aria-hidden', 'true');
  // only restore scroll if no other modal open
  if (!document.querySelector('.modal.is-open')) document.body.style.overflow = '';
}

// ---------- API Status ----------
async function updateApiStatus() {
  apiDot.className = 'api-dot';
  apiStatusText.textContent = 'Checking backend…';
  const res = await API.checkBackend();
  State.backendOk = res.ok;
  if (res.ok) {
    apiDot.classList.add('ok');
    apiStatusText.textContent = API.isDemoMode() ? 'Backend online · Demo mode on' : 'Backend online';
    if (API.isDemoMode()) apiDot.classList.add('demo');
  } else {
    apiDot.classList.add('off');
    apiStatusText.textContent = API.isDemoMode() ? 'Backend offline · Demo mode on' : 'Backend offline';
  }
  console.log('[app] backend check:', res, 'demoMode:', API.isDemoMode());
}

// ---------- Data Loading (orchestrator) ----------
export async function refreshAll() {
  await updateApiStatus();
  // load in parallel, each module handles its own fallback/error
  await Promise.allSettled([
    loadBentos(),
    loadSales(),
    loadInteractions(),
    loadLatestPrediction(),
    loadPredictionHistory(),
  ]);
  await refreshDashboard();
  toast('Data refreshed', 'info', 2000);
}

// ---------- Init ----------
function initDateChip() {
  const now = new Date();
  const opts = { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' };
  currentDateText.textContent = now.toLocaleDateString('en-US', opts);
}

function bindEvents() {
  // nav
  document.querySelectorAll('.nav-item').forEach(btn => {
    btn.addEventListener('click', () => setActiveView(btn.dataset.view));
  });
  sidebarToggle.addEventListener('click', openSidebar);
  sidebarClose.addEventListener('click', closeSidebar);
  sidebarOverlay.addEventListener('click', closeSidebar);

  // demo toggle
  demoToggle.checked = API.isDemoMode();
  demoToggle.addEventListener('change', () => {
    API.setDemoMode(demoToggle.checked);
    updateApiStatus();
    toast(demoToggle.checked ? 'Demo mode enabled — sample data will be used where backend is unavailable.' : 'Demo mode disabled — live backend only.', 'info');
    // reload visible data so callers can decide to show demo fallback
    refreshAll();
  });
  document.addEventListener('demoModeChanged', () => {
    updateApiStatus();
  });

  // modals: data-close
  document.querySelectorAll('[data-close]').forEach(btn => {
    btn.addEventListener('click', () => closeModal(btn.dataset.close));
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      document.querySelectorAll('.modal.is-open').forEach(m => closeModal(m.id));
      closeSidebar();
    }
  });

  // confirm dialog
  document.getElementById('confirmYesBtn').addEventListener('click', () => resolveConfirm(true));
  document.getElementById('confirmDialog').addEventListener('click', (e) => {
    if (e.target.id === 'confirmDialog' || e.target.classList.contains('modal-backdrop')) resolveConfirm(false);
  });
  // also wire cancel inside confirm to resolve false
  document.querySelectorAll('#confirmDialog [data-close="confirmDialog"]').forEach(b => b.addEventListener('click', () => resolveConfirm(false)));

  // refresh
  refreshAllBtn.addEventListener('click', refreshAll);
}

async function main() {
  initDateChip();
  bindEvents();

  // Restore last view
  let initialView = 'dashboard';
  try { initialView = localStorage.getItem('bentoflow_view') || 'dashboard'; } catch {}
  if (!VIEW_META[initialView]) initialView = 'dashboard';
  setActiveView(initialView);

  // Init modules (bind their own form handlers)
  initBentos();
  initSales();
  initInteractions();
  initPredictions();
  initDashboard();

  if (window.lucide) lucide.createIcons();

  // Initial data load
  await updateApiStatus();
  // fire-and-forget parallel loads (modules show their own loading states)
  Promise.allSettled([loadBentos(), loadSales(), loadInteractions(), loadLatestPrediction(), loadPredictionHistory()]).then(() => {
    refreshDashboard();
  });

  console.log('[app] BentoFlow initialized. API base:', API.baseUrl(), 'demoMode:', API.isDemoMode());
}

document.addEventListener('DOMContentLoaded', main);
