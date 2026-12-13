/* sales.js — Sales form, validation, table, insights */
import * as API from './api.js';
import { State, toast, escapeHtml } from './app.js';
import { refreshDashboard } from './dashboard.js';

const els = {
  form: document.getElementById('salesForm'),
  bentoId: document.getElementById('saleBentoId'),
  date: document.getElementById('saleDate'),
  produced: document.getElementById('saleProduced'),
  sold: document.getElementById('saleSold'),
  wasted: document.getElementById('saleWasted'),
  discount: document.getElementById('saleDiscount'),
  submitBtn: document.getElementById('saleSubmitBtn'),
  crossError: document.getElementById('saleCrossError'),
  loading: document.getElementById('salesLoading'),
  error: document.getElementById('salesError'),
  empty: document.getElementById('salesEmpty'),
  tableBody: document.getElementById('salesTableBody'),
  count: document.getElementById('salesCount'),
  dateFilter: document.getElementById('salesDateFilter'),
  filterBtn: document.getElementById('salesFilterBtn'),
  clearFilterBtn: document.getElementById('salesClearFilterBtn'),
  insightSold: document.getElementById('saleInsightSold'),
  insightWastePct: document.getElementById('saleInsightWastePct'),
  insightCount: document.getElementById('saleInsightCount'),
};

let allSales = [];

export function initSales() {
  // default date = today
  els.date.value = API.todayISO();
  els.form.addEventListener('submit', onSubmit);
  els.form.addEventListener('reset', () => {
    setTimeout(() => {
      clearAllErrors();
      els.crossError.classList.add('hidden');
      els.date.value = API.todayISO();
    }, 0);
  });
  // live validation on blur/input
  ['bentoId','date','produced','sold','wasted','discount'].forEach(k => {
    const map = { bentoId: 'saleBentoId', date: 'saleDate', produced: 'saleProduced', sold: 'saleSold', wasted: 'saleWasted', discount: 'saleDiscount' };
    const input = document.getElementById(map[k]);
    if (!input) return;
    input.addEventListener('blur', () => validateField(k));
    input.addEventListener('input', () => { clearFieldError(k); validateCross(); });
    input.addEventListener('change', () => { clearFieldError(k); validateCross(); });
  });
  els.filterBtn.addEventListener('click', () => loadSales({ date: els.dateFilter.value || undefined }));
  els.clearFilterBtn.addEventListener('click', () => { els.dateFilter.value=''; loadSales(); });
  document.addEventListener('demoModeChanged', () => loadSales( currentFilter() ));
}

function currentFilter() {
  return els.dateFilter.value ? { date: els.dateFilter.value } : {};
}

export async function loadSales(params) {
  const filter = params ?? currentFilter();
  els.loading.classList.remove('hidden');
  els.error.classList.add('hidden');
  try {
    const data = await API.getSales(filter);
    allSales = Array.isArray(data) ? data : [];
    State.sales = allSales;
    console.log('[sales] loaded', allSales.length, filter);
    renderSales();
    refreshDashboard();
  } catch (err) {
    console.warn('[sales] load failed', err);
    if (API.isDemoMode()) {
      let demo = [...API.DEMO_SALES];
      if (filter.date) demo = demo.filter(s => s.date === filter.date);
      allSales = demo;
      State.sales = allSales;
      renderSales(true);
      els.error.innerHTML = `Backend unavailable — showing <strong>demo data</strong>. Disable demo mode to hide this fallback.`;
      els.error.className = 'alert alert-info';
      els.error.classList.remove('hidden');
    } else {
      allSales = [];
      State.sales = [];
      renderSales();
      els.error.textContent = (err.message || 'Failed to load sales.') + ' Enable Demo Mode to preview with sample data.';
      els.error.className = 'alert alert-error';
      els.error.classList.remove('hidden');
    }
  } finally {
    els.loading.classList.add('hidden');
  }
}

function bentoName(bentoId) {
  const b = (State.bentos || []).find(x => String(x.id) === String(bentoId));
  return b ? b.name : `#${bentoId}`;
}

function renderSales(isDemoFallback=false) {
  // insights
  const today = API.todayISO();
  const todays = allSales.filter(s => s.date === today);
  // if filtered view, insights should still reflect today OR filtered? Use today if no filter, else filtered count
  const useToday = !els.dateFilter.value;
  const base = useToday ? todays : allSales;
  const sold = base.reduce((a,s)=>a+Number(s.quantitySold||0),0);
  const produced = base.reduce((a,s)=>a+Number(s.quantityProduced||0),0);
  const wasted = base.reduce((a,s)=>a+Number(s.quantityWasted||0),0);
  const wastePct = produced ? (wasted/produced*100) : null;
  els.insightSold.textContent = base.length ? String(sold) : '—';
  els.insightCount.textContent = String(allSales.length);
  els.insightWastePct.textContent = wastePct==null ? '—' : wastePct.toFixed(1)+'%';

  els.count.textContent = `${allSales.length} record(s)${isDemoFallback ? ' · demo data' : ''}`;
  if (!allSales.length) {
    els.empty.classList.remove('hidden');
    els.tableBody.innerHTML = '';
    return;
  }
  els.empty.classList.add('hidden');
  // sort by date desc then id desc
  const sorted = [...allSales].sort((a,b)=> (b.date.localeCompare(a.date)) || (b.id - a.id));
  els.tableBody.innerHTML = sorted.map(s => {
    const wPct = s.quantityProduced ? (s.quantityWasted / s.quantityProduced * 100) : null;
    const wPctLabel = wPct==null ? '—' : wPct.toFixed(1)+'%';
    const barPct = wPct==null ? 0 : Math.min(100, wPct);
    const barClass = wPct>15 ? 'coral' : wPct>7 ? 'amber' : '';
    return `
      <tr>
        <td><strong>${escapeHtml(bentoName(s.bentoId))}</strong></td>
        <td class="mono">${escapeHtml(s.date)}</td>
        <td class="mono">${s.quantityProduced}</td>
        <td class="mono" style="font-weight:700">${s.quantitySold}</td>
        <td class="mono">${s.quantityWasted}</td>
        <td><span class="category-pill">${s.discountApplied ?? 0}%</span></td>
        <td>
          <span class="mono" style="font-weight:600">${wPctLabel}</span>
          <span class="mini-bar" aria-hidden="true"><span class="mini-bar-fill ${barClass}" style="width:${barPct}%"></span></span>
        </td>
      </tr>
    `;
  }).join('');
}

// ---------- Validation ----------
function validateField(key) {
  let msg = '';
  if (key === 'bentoId') {
    if (!els.bentoId.value) msg = 'Select a bento type.';
    else if (!State.bentos.some(b => String(b.id)===String(els.bentoId.value))) msg = 'Selected bento does not exist.';
  }
  if (key === 'date') {
    const v = els.date.value.trim();
    if (!v) msg = 'Date is required.';
    else if (!/^\d{4}-\d{2}-\d{2}$/.test(v)) msg = 'Use YYYY-MM-DD.';
    else {
      const d = new Date(v + 'T12:00:00');
      if (isNaN(d.getTime())) msg = 'Invalid date.';
    }
  }
  if (key === 'produced' || key === 'sold' || key === 'wasted') {
    const map = { produced: 'saleProduced', sold: 'saleSold', wasted: 'saleWasted' };
    const input = document.getElementById(map[key]);
    const raw = input.value.trim();
    if (raw === '') msg = 'Required.';
    else {
      const n = Number(raw);
      if (!Number.isInteger(n) || n < 0) msg = 'Must be a non-negative integer.';
    }
  }
  if (key === 'discount') {
    const raw = els.discount.value.trim();
    if (raw === '') { /* optional, treat as 0 */ }
    else {
      const n = Number(raw);
      if (!Number.isFinite(n) || n < 0 || n > 100) msg = 'Must be between 0 and 100.';
      else if (!Number.isInteger(n)) msg = 'Must be a whole number.';
    }
  }
  setFieldError(key, msg);
  return !msg;
}

function validateCross() {
  const p = Number(els.produced.value);
  const s = Number(els.sold.value);
  const w = Number(els.wasted.value);
  let msg = '';
  if (Number.isInteger(p) && Number.isInteger(s) && Number.isInteger(w) && p>=0 && s>=0 && w>=0) {
    if (s + w > p) msg = `Sold (${s}) + wasted (${w}) = ${s+w} exceeds produced (${p}). Adjust quantities.`;
  }
  if (msg) {
    els.crossError.textContent = msg;
    els.crossError.classList.remove('hidden');
  } else {
    els.crossError.classList.add('hidden');
  }
  return !msg;
}

function validateForm() {
  let ok = true;
  for (const k of ['bentoId','date','produced','sold','wasted','discount']) if (!validateField(k)) ok = false;
  if (!validateCross()) ok = false;
  return ok;
}

// error UI
const fieldMap = {
  bentoId: ['saleBentoId','saleBentoIdError'],
  date: ['saleDate','saleDateError'],
  produced: ['saleProduced','saleProducedError'],
  sold: ['saleSold','saleSoldError'],
  wasted: ['saleWasted','saleWastedError'],
  discount: ['saleDiscount','saleDiscountError'],
};
function setFieldError(key, msg) {
  const [inputId, errId] = fieldMap[key];
  const input = document.getElementById(inputId);
  const errEl = document.getElementById(errId);
  const field = input.closest('.field');
  if (msg) { field.classList.add('has-error'); errEl.textContent = msg; }
  else { field.classList.remove('has-error'); errEl.textContent = ''; }
}
function clearFieldError(key) {
  const [inputId, errId] = fieldMap[key];
  const input = document.getElementById(inputId);
  const field = input.closest('.field');
  // eagerly clear on input for responsiveness
  field.classList.remove('has-error');
  document.getElementById(errId).textContent = '';
}
function clearAllErrors() {
  Object.keys(fieldMap).forEach(k => clearFieldError(k));
}

async function onSubmit(e) {
  e.preventDefault();
  if (!validateForm()) {
    toast('Please fix the highlighted fields', 'error');
    return;
  }
  const payload = {
    bentoId: Number(els.bentoId.value),
    date: els.date.value,
    quantityProduced: Number(els.produced.value),
    quantitySold: Number(els.sold.value),
    quantityWasted: Number(els.wasted.value),
    discountApplied: els.discount.value === '' ? 0 : Number(els.discount.value),
  };
  els.submitBtn.disabled = true;
  const prevText = els.submitBtn.innerHTML;
  els.submitBtn.innerHTML = '<span class="spinner" style="width:14px;height:14px;border-width:2px"></span> Saving…';
  try {
    await API.createSale(payload);
    toast('Sale record saved', 'success');
    els.form.reset();
    els.date.value = API.todayISO();
    els.discount.value = '0';
    clearAllErrors();
    els.crossError.classList.add('hidden');
    await loadSales();
  } catch (err) {
    console.warn('[sales] create failed', err);
    toast(err.message || 'Failed to save sale', 'error');
  } finally {
    els.submitBtn.disabled = false;
    els.submitBtn.innerHTML = prevText;
    if (window.lucide) lucide.createIcons();
  }
}
