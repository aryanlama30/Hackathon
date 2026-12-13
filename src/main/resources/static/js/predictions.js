/* predictions.js — Demand forecasting: range display, confidence, history */
import * as API from './api.js';
import { State, toast, escapeHtml } from './app.js';
import { refreshDashboard } from './dashboard.js';

const els = {
  tomorrowLabel: document.getElementById('predictionTomorrowLabel'),
  predictBtn: document.getElementById('predictBtn'),
  loading: document.getElementById('predictionLoading'),
  error: document.getElementById('predictionError'),
  result: document.getElementById('predictionResult'),
  empty: document.getElementById('predictionEmpty'),
  predDate: document.getElementById('predDate'),
  predTotalRange: document.getElementById('predTotalRange'),
  predBentoCount: document.getElementById('predBentoCount'),
  predConfidenceSummary: document.getElementById('predConfidenceSummary'),
  resultBody: document.getElementById('predictionResultBody'),
  historyList: document.getElementById('predictionHistoryList'),
  historyLoading: document.getElementById('predictionHistoryLoading'),
  historyError: document.getElementById('predictionHistoryError'),
  historyEmpty: document.getElementById('predictionHistoryEmpty'),
  reloadBtn: document.getElementById('reloadPredictionsBtn'),
};

let predictionChart = null;
let generating = false;

const CONFIDENCE_COLORS = {
  HIGH: { bg: 'rgba(26,122,76,0.92)', border: '#1a7a4c' },
  MEDIUM: { bg: 'rgba(217,119,6,0.92)', border: '#d97706' },
  LOW: { bg: 'rgba(220,38,38,0.92)', border: '#dc2626' },
};

function confColor(confidence) {
  return CONFIDENCE_COLORS[(confidence || '').toUpperCase()] || CONFIDENCE_COLORS.LOW;
}

function rangeOf(p) {
  const min = Number(p.predictedDemandMin ?? p.predictedDemand ?? 0);
  const max = Number(p.predictedDemandMax ?? p.predictedDemand ?? 0);
  return { min, max };
}

function confPill(confidence) {
  const c = (confidence || 'LOW').toUpperCase();
  return `<span class="conf-pill conf-${c.toLowerCase()}">${c}</span>`;
}

export function initPredictions() {
  updateTomorrowLabel();
  els.predictBtn.addEventListener('click', onGenerate);
  els.reloadBtn.addEventListener('click', () => loadPredictionHistory());
  // update tomorrow label at midnight boundary if tab stays open
  setInterval(updateTomorrowLabel, 60_000);
}

function updateTomorrowLabel(){
  const iso = API.tomorrowISO();
  els.tomorrowLabel.textContent = `Tomorrow: ${iso} (${formatWeekday(iso)})`;
}
function formatWeekday(iso){
  try { return new Date(iso+'T12:00:00').toLocaleDateString('en-US',{weekday:'long'}); } catch { return ''; }
}

// ---------- Latest ----------
export async function loadLatestPrediction(){
  try{
    const data = await API.getLatestPrediction();
    if (data && data.predictions && data.predictions.length) {
      State.latestPrediction = data;
      renderResult(data);
      refreshDashboard();
      return;
    }
    State.latestPrediction = null;
    showEmpty();
  }catch(err){
    // Expected when nothing has been generated yet (404) — show the empty state.
    console.warn('[predictions] latest failed', err);
    State.latestPrediction = null;
    showEmpty();
  }
}

function showEmpty(){
  els.result.classList.add('hidden');
  els.empty.classList.remove('hidden');
  els.error.classList.add('hidden');
  if (predictionChart) { predictionChart.destroy(); predictionChart = null; }
}

function renderResult(data){
  els.result.classList.remove('hidden');
  els.empty.classList.add('hidden');
  els.error.classList.add('hidden');

  const preds = data.predictions || [];
  const totalMin = preds.reduce((a,p)=>a+rangeOf(p).min, 0);
  const totalMax = preds.reduce((a,p)=>a+rangeOf(p).max, 0);
  const counts = { HIGH: 0, MEDIUM: 0, LOW: 0 };
  preds.forEach(p => { const c = (p.confidence || 'LOW').toUpperCase(); counts[c] = (counts[c] ?? 0) + 1; });

  els.predDate.textContent = data.predictionDate || '—';
  els.predTotalRange.textContent = `${totalMin} – ${totalMax}`;
  els.predBentoCount.textContent = String(preds.length);
  els.predConfidenceSummary.innerHTML = ['HIGH','MEDIUM','LOW']
    .filter(c => counts[c] > 0)
    .map(c => `<span class="conf-pill conf-${c.toLowerCase()}" style="margin-right:6px">${counts[c]} ${c}</span>`)
    .join('') || '—';

  els.resultBody.innerHTML = preds.map(p => {
    const { min, max } = rangeOf(p);
    return `
      <tr>
        <td><strong>${escapeHtml(p.bentoName || '#'+p.bentoId)}</strong></td>
        <td class="mono" style="font-weight:700;white-space:nowrap">${min} – ${max} units</td>
        <td>${confPill(p.confidence)}</td>
        <td class="explanation-cell">${escapeHtml(p.explanation || 'No explanation available.')}</td>
      </tr>
    `;
  }).join('');

  renderPredictionChart(preds);
}

// ---------- Generate ----------
async function onGenerate(){
  if (generating) return;
  const predictionDate = API.tomorrowISO();
  generating = true;
  els.predictBtn.disabled = true;
  els.predictBtn.innerHTML = '<span class="spinner" style="width:16px;height:16px;border-width:2px;border-top-color:#fff"></span> Generating…';
  els.loading.classList.remove('hidden');
  els.error.classList.add('hidden');

  try{
    const result = await API.generatePrediction(predictionDate);
    console.log('[predictions] generated', result);
    State.latestPrediction = result;
    renderResult(result);
    refreshDashboard();
    toast(`Forecast for ${result.predictionDate || predictionDate} generated`, 'success');
    await loadPredictionHistory();
  }catch(err){
    console.warn('[predictions] generate failed', err);
    els.error.textContent = err.message || 'Failed to generate prediction. Check that /api/predictions/generate is implemented and the backend is running.';
    els.error.className = 'alert alert-error';
    els.error.classList.remove('hidden');
    toast(err.message || 'Prediction failed', 'error');
  }finally{
    generating=false;
    els.predictBtn.disabled=false;
    els.predictBtn.innerHTML = '<i data-lucide="wand-2"></i> Predict Tomorrow’s Demand';
    els.loading.classList.add('hidden');
    if (window.lucide) lucide.createIcons();
  }
}

// ---------- Chart (floating range bars, coloured by confidence) ----------
function renderPredictionChart(predictions){
  const canvas = document.getElementById('predictionChart');
  if (!canvas || !window.Chart) return;
  if (predictionChart) predictionChart.destroy();

  const labels = predictions.map(p=>p.bentoName || '#'+p.bentoId);
  const shortLabels = labels.map(n => n.length>16 ? n.slice(0,15)+'…' : n);
  const ranges = predictions.map(p=>{ const r = rangeOf(p); return [r.min, r.max]; });
  const bgColors = predictions.map(p=>confColor(p.confidence).bg);
  const borderColors = predictions.map(p=>confColor(p.confidence).border);

  predictionChart = new Chart(canvas, {
    type: 'bar',
    data: {
      labels: shortLabels,
      datasets: [{
        label: 'Predicted demand range',
        data: ranges,
        backgroundColor: bgColors,
        borderColor: borderColors,
        borderWidth: 1,
        borderRadius: 8,
        barPercentage: 0.6,
      }]
    },
    options: {
      responsive: true, maintainAspectRatio: false,
      interaction: { intersect:false, mode:'index' },
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor:'#0d1b12', titleColor:'#fff', bodyColor:'#d7e8dd', borderColor:'rgba(255,255,255,0.08)', borderWidth:1, padding:10, cornerRadius:10, displayColors:true,
          callbacks:{
            title:(items)=> labels[items[0].dataIndex],
            label:(item)=>{
              const p = predictions[item.dataIndex];
              const { min, max } = rangeOf(p);
              return `Predicted: ${min} – ${max} units · ${ (p.confidence || 'LOW').toUpperCase() }`;
            },
          }
        }
      },
      scales: {
        x:{ grid:{display:false}, ticks:{ color:'#8a9a92', font:{size:11,weight:'500'}, maxRotation:18 }, border:{display:false} },
        y:{ beginAtZero:true, grid:{ color:'rgba(227,233,227,0.9)' }, ticks:{ color:'#8a9a92', precision:0 }, border:{display:false}, title:{display:true,text:'units', color:'#8a9a92', font:{size:11}} }
      }
    }
  });
}

// ---------- History ----------
export async function loadPredictionHistory(){
  els.historyLoading.classList.remove('hidden');
  els.historyError.classList.add('hidden');
  try{
    const data = await API.getPredictions();
    const list = Array.isArray(data) ? data : (data?.content ?? []);
    State.predictionHistory = list;
    renderHistory(groupByDate(list));
  }catch(err){
    console.warn('[predictions] history failed', err);
    State.predictionHistory = [];
    renderHistory([]);
    els.historyError.textContent = err.message || 'Failed to load prediction history.';
    els.historyError.className = 'alert alert-error';
    els.historyError.classList.remove('hidden');
  }finally{
    els.historyLoading.classList.add('hidden');
  }
}

// The API returns one row per prediction record; group them into batches by date.
function groupByDate(list){
  const groups = new Map();
  for (const entry of list) {
    const key = entry.predictionDate || 'unknown';
    if (!groups.has(key)) {
      groups.set(key, { predictionDate: key, generatedAt: entry.generatedAt, predictions: [] });
    }
    const g = groups.get(key);
    if (entry.generatedAt && (!g.generatedAt || entry.generatedAt > g.generatedAt)) {
      g.generatedAt = entry.generatedAt;
    }
    g.predictions.push(entry);
  }
  return [...groups.values()].sort((a,b)=> (b.predictionDate||'').localeCompare(a.predictionDate||''));
}

function renderHistory(groups){
  if (!groups.length){
    els.historyEmpty.classList.remove('hidden');
    els.historyList.innerHTML='';
    return;
  }
  els.historyEmpty.classList.add('hidden');
  els.historyList.innerHTML = groups.map(group => {
    const preds = group.predictions;
    const totalMin = preds.reduce((a,p)=>a+rangeOf(p).min,0);
    const totalMax = preds.reduce((a,p)=>a+rangeOf(p).max,0);
    return `
      <div class="history-item">
        <div class="history-head">
          <span class="history-date"><i data-lucide="calendar"></i> ${escapeHtml(group.predictionDate)}</span>
          <span class="history-meta">Total demand ${totalMin} – ${totalMax} units · ${preds.length} bento type(s)</span>
        </div>
        <div class="history-table">
          <table>
            <thead><tr><th>Bento</th><th>Predicted Demand</th><th>Confidence</th></tr></thead>
            <tbody>
              ${preds.map(p=>{
                const { min, max } = rangeOf(p);
                return `<tr>
                  <td>${escapeHtml(p.bentoName||'#'+p.bentoId)}</td>
                  <td class="mono">${min} – ${max}</td>
                  <td>${confPill(p.confidence)}</td>
                </tr>`;
              }).join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }).join('');
  if (window.lucide) lucide.createIcons();
}
