/* interactions.js — Customer interaction recording */
import * as API from './api.js';
import { State, toast, escapeHtml } from './app.js';
import { refreshDashboard } from './dashboard.js';

const els = {
  form: document.getElementById('interactionForm'),
  bentoId: document.getElementById('interactionBentoId'),
  date: document.getElementById('interactionDate'),
  pickups: document.getElementById('interactionPickups'),
  returns: document.getElementById('interactionReturns'),
  relocations: document.getElementById('interactionRelocations'),
  submitBtn: document.getElementById('interactionSubmitBtn'),
  loading: document.getElementById('interactionsLoading'),
  error: document.getElementById('interactionsError'),
  empty: document.getElementById('interactionsEmpty'),
  tableBody: document.getElementById('interactionsTableBody'),
  count: document.getElementById('interactionsCount'),
};

let allInteractions = [];

export function initInteractions() {
  els.date.value = API.todayISO();
  els.form.addEventListener('submit', onSubmit);
  els.form.addEventListener('reset', () => {
    setTimeout(() => {
      clearAllErrors();
      els.date.value = API.todayISO();
    }, 0);
  });
  ['bentoId','date','pickups','returns','relocations'].forEach(k => {
    const map = { bentoId:'interactionBentoId', date:'interactionDate', pickups:'interactionPickups', returns:'interactionReturns', relocations:'interactionRelocations' };
    const input = document.getElementById(map[k]);
    if (!input) return;
    input.addEventListener('blur', () => validateField(k));
    input.addEventListener('input', () => clearFieldError(k));
    input.addEventListener('change', () => clearFieldError(k));
  });
  document.addEventListener('demoModeChanged', () => loadInteractions());
}

export async function loadInteractions() {
  els.loading.classList.remove('hidden');
  els.error.classList.add('hidden');
  try {
    const data = await API.getInteractions();
    allInteractions = Array.isArray(data) ? data : [];
    State.interactions = allInteractions;
    console.log('[interactions] loaded', allInteractions.length);
    renderInteractions();
  } catch (err) {
    console.warn('[interactions] load failed', err);
    if (API.isDemoMode()) {
      allInteractions = [...API.DEMO_INTERACTIONS];
      State.interactions = allInteractions;
      renderInteractions(true);
      els.error.innerHTML = `Backend unavailable — showing <strong>demo data</strong>.`;
      els.error.className = 'alert alert-info';
      els.error.classList.remove('hidden');
    } else {
      allInteractions = [];
      State.interactions = [];
      renderInteractions();
      els.error.textContent = (err.message || 'Failed to load interactions.') + ' Enable Demo Mode to preview with sample data.';
      els.error.className = 'alert alert-error';
      els.error.classList.remove('hidden');
    }
  } finally {
    els.loading.classList.add('hidden');
  }
}

function bentoName(id) {
  const b = (State.bentos||[]).find(x=>String(x.id)===String(id));
  return b ? b.name : `#${id}`;
}

function renderInteractions(isDemo=false) {
  els.count.textContent = `${allInteractions.length} record(s)${isDemo ? ' · demo data' : ''}`;
  if (!allInteractions.length) {
    els.empty.classList.remove('hidden');
    els.tableBody.innerHTML = '';
    return;
  }
  els.empty.classList.add('hidden');
  const sorted = [...allInteractions].sort((a,b)=> (b.date.localeCompare(a.date)) || (b.id - a.id));
  els.tableBody.innerHTML = sorted.map(r => {
    const engagement = (r.pickups||0) + (r.relocations||0);
    return `
      <tr>
        <td><strong>${escapeHtml(bentoName(r.bentoId))}</strong></td>
        <td class="mono">${escapeHtml(r.date)}</td>
        <td class="mono">${r.pickups}</td>
        <td class="mono">${r.returns}</td>
        <td class="mono">${r.relocations}</td>
        <td><span class="category-pill">${engagement} touches</span></td>
      </tr>
    `;
  }).join('');
}

// Validation
const fieldMap = {
  bentoId: ['interactionBentoId','interactionBentoIdError'],
  date: ['interactionDate','interactionDateError'],
  pickups: ['interactionPickups','interactionPickupsError'],
  returns: ['interactionReturns','interactionReturnsError'],
  relocations: ['interactionRelocations','interactionRelocationsError'],
};
function validateField(key) {
  let msg='';
  if (key==='bentoId') {
    if (!els.bentoId.value) msg='Select a bento type.';
    else if (!State.bentos.some(b=>String(b.id)===String(els.bentoId.value))) msg='Selected bento does not exist.';
  }
  if (key==='date') {
    const v = els.date.value.trim();
    if (!v) msg='Date is required.';
    else if (!/^\d{4}-\d{2}-\d{2}$/.test(v)) msg='Use YYYY-MM-DD.';
    else if (isNaN(new Date(v+'T12:00:00').getTime())) msg='Invalid date.';
  }
  if (['pickups','returns','relocations'].includes(key)) {
    const map = { pickups:'interactionPickups', returns:'interactionReturns', relocations:'interactionRelocations' };
    const raw = document.getElementById(map[key]).value.trim();
    if (raw==='') msg='Required.';
    else {
      const n = Number(raw);
      if (!Number.isInteger(n) || n<0) msg='Must be a non-negative integer.';
    }
  }
  setFieldError(key, msg);
  return !msg;
}
function validateForm(){
  let ok=true;
  for (const k of Object.keys(fieldMap)) if (!validateField(k)) ok=false;
  return ok;
}
function setFieldError(key, msg){
  const [inputId, errId]=fieldMap[key];
  const input=document.getElementById(inputId);
  const field=input.closest('.field');
  const errEl=document.getElementById(errId);
  if (msg){ field.classList.add('has-error'); errEl.textContent=msg; }
  else { field.classList.remove('has-error'); errEl.textContent=''; }
}
function clearFieldError(key){
  const [inputId, errId]=fieldMap[key];
  const input=document.getElementById(inputId);
  input.closest('.field').classList.remove('has-error');
  document.getElementById(errId).textContent='';
}
function clearAllErrors(){ Object.keys(fieldMap).forEach(k=>clearFieldError(k)); }

async function onSubmit(e){
  e.preventDefault();
  if (!validateForm()) { toast('Please fix the highlighted fields','error'); return; }
  const payload = {
    bentoId: Number(els.bentoId.value),
    date: els.date.value,
    pickups: Number(els.pickups.value),
    returns: Number(els.returns.value),
    relocations: Number(els.relocations.value),
  };
  els.submitBtn.disabled=true;
  const prev=els.submitBtn.innerHTML;
  els.submitBtn.innerHTML='<span class="spinner" style="width:14px;height:14px;border-width:2px"></span> Saving…';
  try{
    await API.createInteraction(payload);
    toast('Interaction saved','success');
    els.form.reset();
    els.date.value=API.todayISO();
    clearAllErrors();
    await loadInteractions();
  }catch(err){
    console.warn('[interactions] create failed',err);
    toast(err.message||'Failed to save interaction','error');
  }finally{
    els.submitBtn.disabled=false;
    els.submitBtn.innerHTML=prev;
    if (window.lucide) lucide.createIcons();
  }
}
