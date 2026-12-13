/* bentos.js — Bento CRUD, search, filter, modal, validation */
import * as API from './api.js';
import { State, toast, confirmDialog, openModal, closeModal, escapeHtml } from './app.js';
import { refreshDashboard } from './dashboard.js';

const els = {
  loading: document.getElementById('bentoLoading'),
  error: document.getElementById('bentoError'),
  empty: document.getElementById('bentoEmpty'),
  tableBody: document.getElementById('bentoTableBody'),
  count: document.getElementById('bentoCount'),
  search: document.getElementById('bentoSearch'),
  categoryFilter: document.getElementById('bentoCategoryFilter'),
  statusFilter: document.getElementById('bentoStatusFilter'),
  addBtn: document.getElementById('addBentoBtn'),
  emptyCta: document.getElementById('bentoEmptyCta'),
  form: document.getElementById('bentoForm'),
  modalTitle: document.getElementById('bentoModalTitle'),
  submitBtn: document.getElementById('bentoSubmitBtn'),
  submitLabel: document.getElementById('bentoSubmitLabel'),
  // fields
  name: document.getElementById('bentoName'),
  description: document.getElementById('bentoDescription'),
  price: document.getElementById('bentoPrice'),
  category: document.getElementById('bentoCategory'),
  active: document.getElementById('bentoActive'),
};

let editingId = null;
let allBentos = []; // raw from API

export function initBentos() {
  els.addBtn.addEventListener('click', () => openCreate());
  els.emptyCta.addEventListener('click', () => openCreate());
  els.form.addEventListener('submit', onSubmit);
  els.search.addEventListener('input', renderTable);
  els.categoryFilter.addEventListener('change', renderTable);
  els.statusFilter.addEventListener('change', renderTable);

  // live validation
  ['name','price','category'].forEach(k => {
    els[k].addEventListener('blur', () => validateField(k));
    els[k].addEventListener('input', () => clearFieldError(k));
  });

  document.addEventListener('demoModeChanged', () => loadBentos());
}

export async function loadBentos() {
  showLoading(true);
  hideError();
  try {
    const data = await API.getBentos();
    allBentos = Array.isArray(data) ? data : [];
    State.bentos = allBentos;
    console.log('[bentos] loaded', allBentos.length);
    populateCategoryFilter();
    renderTable();
    refreshDashboard();
  } catch (err) {
    console.warn('[bentos] load failed', err);
    if (API.isDemoMode()) {
      allBentos = [...API.DEMO_BENTOS];
      State.bentos = allBentos;
      populateCategoryFilter();
      renderTable();
      showError(`Backend unavailable — showing <strong>demo data</strong> (clearly labeled). Enable demo mode to keep this fallback.`, true);
    } else {
      allBentos = [];
      State.bentos = [];
      renderTable();
      showError(`${escapeHtml(err.message || 'Failed to load bentos.')} <br><span style="opacity:.85">If the backend is not running, enable <strong>Demo Mode</strong> in the sidebar to preview with sample data.</span>`);
    }
  } finally {
    showLoading(false);
  }
}

function showLoading(on) { els.loading.classList.toggle('hidden', !on); }
function showError(html, isInfo=false) {
  if (!html) { els.error.classList.add('hidden'); return; }
  els.error.innerHTML = html;
  els.error.className = isInfo ? 'alert alert-info' : 'alert alert-error';
  els.error.classList.remove('hidden');
}
function hideError(){ els.error.classList.add('hidden'); }

function populateCategoryFilter() {
  const cats = [...new Set(allBentos.map(b => b.category).filter(Boolean))].sort();
  const current = els.categoryFilter.value;
  els.categoryFilter.innerHTML = '<option value="">All categories</option>' + cats.map(c => `<option value="${escapeHtml(c)}">${escapeHtml(c)}</option>`).join('');
  if (cats.includes(current)) els.categoryFilter.value = current;
}

function filteredBentos() {
  const q = els.search.value.trim().toLowerCase();
  const cat = els.categoryFilter.value;
  const status = els.statusFilter.value;
  return allBentos.filter(b => {
    if (q && !(`${b.name} ${b.description||''}`.toLowerCase().includes(q))) return false;
    if (cat && b.category !== cat) return false;
    if (status === 'active' && !b.active) return false;
    if (status === 'inactive' && b.active) return false;
    return true;
  });
}

function renderTable() {
  const list = filteredBentos();
  els.count.textContent = `${list.length} bento${list.length!==1?'s':''}${list.length !== allBentos.length ? ` (filtered from ${allBentos.length})` : ''}`;

  // also update bento dropdowns in sales/interactions
  updateExternalBentoSelects();

  if (!allBentos.length) {
    els.empty.classList.remove('hidden');
    els.tableBody.innerHTML = '';
    return;
  }
  if (!list.length) {
    els.empty.classList.remove('hidden');
    els.empty.querySelector('h3').textContent = 'No matching bentos';
    els.empty.querySelector('p').textContent = 'Try a different search or filter.';
    els.tableBody.innerHTML = '';
    return;
  }
  els.empty.classList.add('hidden');

  els.tableBody.innerHTML = list.map(b => `
    <tr>
      <td>
        <div class="bento-cell">
          <div class="bento-thumb"><i data-lucide="utensils"></i></div>
          <div>
            <div class="bento-name">${escapeHtml(b.name)}</div>
            <div class="bento-desc">${escapeHtml(b.description || '—')}</div>
          </div>
        </div>
      </td>
      <td><span class="category-pill">${escapeHtml(b.category || '—')}</span></td>
      <td class="mono" style="font-weight:700">${API.formatYen(b.price)}</td>
      <td><span class="status-pill ${b.active ? 'active' : 'inactive'}">${b.active ? 'Active' : 'Inactive'}</span></td>
      <td>
        <div class="actions-cell">
          <button class="icon-action" data-action="edit" data-id="${b.id}" aria-label="Edit ${escapeHtml(b.name)}"><i data-lucide="pencil"></i></button>
          <button class="icon-action danger" data-action="delete" data-id="${b.id}" aria-label="Delete ${escapeHtml(b.name)}"><i data-lucide="trash-2"></i></button>
        </div>
      </td>
    </tr>
  `).join('');

  if (window.lucide) lucide.createIcons();

  // wire actions
  els.tableBody.querySelectorAll('[data-action="edit"]').forEach(btn => {
    btn.addEventListener('click', () => openEdit(Number(btn.dataset.id)));
  });
  els.tableBody.querySelectorAll('[data-action="delete"]').forEach(btn => {
    btn.addEventListener('click', () => onDelete(Number(btn.dataset.id)));
  });
}

function updateExternalBentoSelects() {
  const opts = '<option value="">Select a bento</option>' + allBentos.map(b => `<option value="${b.id}">${escapeHtml(b.name)} (${escapeHtml(b.category||'—')})</option>`).join('');
  const saleSel = document.getElementById('saleBentoId');
  const interSel = document.getElementById('interactionBentoId');
  if (saleSel) {
    const prev = saleSel.value;
    saleSel.innerHTML = opts;
    if (prev) saleSel.value = prev;
  }
  if (interSel) {
    const prev = interSel.value;
    interSel.innerHTML = opts;
    if (prev) interSel.value = prev;
  }
}

// ---------- Modal ----------
function openCreate() {
  editingId = null;
  els.modalTitle.textContent = 'Add Bento';
  els.submitLabel.textContent = 'Create Bento';
  els.form.reset();
  els.active.checked = true;
  clearAllErrors();
  openModal('bentoModal');
  els.name.focus();
}

function openEdit(id) {
  const b = allBentos.find(x => x.id === id);
  if (!b) return;
  editingId = id;
  els.modalTitle.textContent = 'Edit Bento';
  els.submitLabel.textContent = 'Save Changes';
  els.name.value = b.name || '';
  els.description.value = b.description || '';
  els.price.value = b.price ?? '';
  els.category.value = b.category || '';
  els.active.checked = !!b.active;
  clearAllErrors();
  openModal('bentoModal');
}

async function onSubmit(e) {
  e.preventDefault();
  if (!validateForm()) return;

  const payload = {
    name: els.name.value.trim(),
    description: els.description.value.trim(),
    price: Number(els.price.value),
    category: els.category.value.trim(),
    active: els.active.checked,
  };

  els.submitBtn.disabled = true;
  els.submitBtn.style.opacity = '0.7';
  try {
    if (editingId == null) {
      await API.createBento(payload);
      toast('Bento created successfully', 'success');
    } else {
      await API.updateBento(editingId, payload);
      toast('Bento updated successfully', 'success');
    }
    closeModal('bentoModal');
    await loadBentos();
  } catch (err) {
    console.warn('[bentos] save failed', err);
    toast(err.message || 'Failed to save bento', 'error');
  } finally {
    els.submitBtn.disabled = false;
    els.submitBtn.style.opacity = '';
  }
}

async function onDelete(id) {
  const b = allBentos.find(x => x.id === id);
  const name = b ? b.name : `#${id}`;
  const ok = await confirmDialog({
    title: 'Delete bento?',
    message: `Delete “${name}”? This cannot be undone. Related sales and predictions will keep their historical references but the bento will be removed from the catalog.`,
    confirmText: 'Delete',
    danger: true,
  });
  if (!ok) return;
  try {
    await API.deleteBento(id);
    toast('Bento deleted', 'success');
    await loadBentos();
  } catch (err) {
    toast(err.message || 'Failed to delete bento', 'error');
  }
}

// ---------- Validation ----------
function validateForm() {
  let ok = true;
  if (!validateField('name')) ok = false;
  if (!validateField('price')) ok = false;
  if (!validateField('category')) ok = false;
  return ok;
}
function validateField(key) {
  let msg = '';
  if (key === 'name') {
    const v = els.name.value.trim();
    if (!v) msg = 'Name is required.';
    else if (v.length < 2) msg = 'Name must be at least 2 characters.';
  }
  if (key === 'price') {
    const raw = els.price.value.trim();
    if (raw === '') msg = 'Price is required.';
    else {
      const n = Number(raw);
      if (!Number.isFinite(n) || n < 0) msg = 'Price must be a non-negative number.';
      else if (!Number.isInteger(n)) msg = 'Price must be a whole number (¥).';
    }
  }
  if (key === 'category') {
    const v = els.category.value.trim();
    if (!v) msg = 'Category is required.';
  }
  setFieldError(key, msg);
  return !msg;
}
function setFieldError(key, msg) {
  const input = els[key];
  const errEl = document.getElementById('bento' + capitalize(key) + 'Error');
  const field = input.closest('.field');
  if (msg) {
    field.classList.add('has-error');
    if (errEl) errEl.textContent = msg;
  } else {
    field.classList.remove('has-error');
    if (errEl) errEl.textContent = '';
  }
}
function clearFieldError(key) {
  const input = els[key];
  if (!input.closest('.field').classList.contains('has-error')) return;
  // don't clear while user is still invalid on blur—only after they fix
  // but we clear eagerly for responsiveness on input
  setFieldError(key, '');
}
function clearAllErrors() {
  ['name','price','category'].forEach(k => setFieldError(k, ''));
  document.querySelectorAll('.field.has-error').forEach(f => f.classList.remove('has-error'));
}
function capitalize(s){ return s.charAt(0).toUpperCase()+s.slice(1); }
