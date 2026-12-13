/* predictions.js — Demand forecasting, chart, history */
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
  predTotalDemand: document.getElementById('predTotalDemand'),
  predTotalProduction: document.getElementById('predTotalProduction'),
  predTotalWaste: document.getElementById('predTotalWaste'),
  resultBody: document.getElementById('predictionResultBody'),
  historyList: document.getElementById('predictionHistoryList'),
  historyLoading: document.getElementById('predictionHistoryLoading'),
  historyError: document.getElementById('predictionHistoryError'),
  historyEmpty: document.getElementById('predictionHistoryEmpty'),
  reloadBtn: document.getElementById('reloadPredictionsBtn'),
};

let predictionChart = null;
let generating = false;

export function initPredictions() {
  updateTomorrowLabel();
  els.predictBtn.addEventListener('click', onGenerate);
  els.reloadBtn.addEventListener('click', () => loadPredictionHistory());
  // update tomorrow label at midnight boundary if tab stays open
  setInterval(updateTomorrowLabel, 60_000);
  document.addEventListener('demoModeChanged', () => {
    // reload history/latest so demo fallback can show
    loadLatestPrediction();
    loadPredictionHistory();
  });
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
    if (data && data.predictions) {
      State.latestPrediction = data;
      console.log('[predictions] latest', data);
      renderResult(data);
      refreshDashboard();
      return;
    }
    // empty response
    State.latestPrediction = null;
    showEmpty();
  }catch(err){
    console.warn('[predictions] latest failed', err);
    if (API.isDemoMode()) {
      // demo fallback for dashboard/display, but clearly we still show empty? Spec: demo mode sample data for demonstration
      // We will show demo as latest but keep error hidden
      const demo = API.demoPredictionsFor(API.tomorrowISO());
      // don't set State.latestPrediction to demo silently for "real" — but for display we can
      // To avoid silent replacement: we keep State.latestPrediction null, but dashboard will use demo fallback.
      // Here, if demo mode, we show demo as latest visually with a note.
      // To satisfy "make it easy to switch", we render demo with a label.
      State._demoLatestNote = true;
      // Still render demo so user sees what prediction UI looks like
      // But we don't persist it as authoritative
      showEmpty(); // keep empty, but also store demo for chart?
      // Instead, if demo mode, render demo:
      State.latestPrediction = demo;
      renderResult(demo, true);
    } else {
      State.latestPrediction = null;
      showEmpty();
      // don't show error toast on initial load — it's expected if no predictions yet
    }
  }
}

function showEmpty(){
  els.result.classList.add('hidden');
  els.empty.classList.remove('hidden');
  els.error.classList.add('hidden');
}

function renderResult(data, isDemo=false){
  els.result.classList.remove('hidden');
  els.empty.classList.add('hidden');
  els.error.classList.add('hidden');

  // KPIs
  els.predDate.textContent = data.predictionDate || '—';
  const totalDemand = (data.predictions||[]).reduce((a,p)=>a+Number(p.predictedDemand||0),0);
  const totalProd = (data.predictions||[]).reduce((a,p)=>a+Number(p.recommendedProduction||0),0);
  const totalWaste = (data.predictions||[]).reduce((a,p)=>a+Number(p.estimatedWaste||0),0);
  els.predTotalDemand.textContent = String(totalDemand);
  els.predTotalProduction.textContent = String(totalProd);
  els.predTotalWaste.textContent = String(totalWaste);

  // if demo, add hint to date
  if (isDemo) {
    els.predDate.innerHTML = `${escapeHtml(data.predictionDate)} <span style="font-weight:600;font-size:11px;background:#fef3c7;border:1px solid #fde68a;padding:2px 7px;border-radius:99px;margin-left:6px;color:#92400e">demo data</span>`;
  }

  // Table
  els.resultBody.innerHTML = (data.predictions||[]).map(p => {
    const over = (p.recommendedProduction||0) - (p.predictedDemand||0);
    const overLabel = over > 0 ? `+${over}` : String(over);
    const pct = p.recommendedProduction ? ((p.estimatedWaste||0)/p.recommendedProduction*100).toFixed(1)+'%' : '—';
    return `
      <tr>
        <td><strong>${escapeHtml(p.bentoName || '#'+p.bentoId)}</strong></td>
        <td class="mono" style="font-weight:700">${p.predictedDemand}</td>
        <td class="mono">${p.recommendedProduction}</td>
        <td class="mono">${p.estimatedWaste} <span class="muted" style="font-size:11px">${pct}</span></td>
        <td class="mono">${overLabel}</td>
      </tr>
    `;
  }).join('');

  renderPredictionChart(data.predictions||[]);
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
    if (API.isDemoMode()) {
      const demo = API.demoPredictionsFor(predictionDate);
      State.latestPrediction = demo;
      renderResult(demo, true);
      refreshDashboard();
      els.error.innerHTML = `Backend prediction engine unavailable — showing <strong>demo forecast</strong> for demonstration. Disable demo mode to hide this fallback.`;
      els.error.className = 'alert alert-info';
      els.error.classList.remove('hidden');
      await loadPredictionHistory(); // will also use demo fallback
    } else {
      els.error.textContent = err.message || 'Failed to generate prediction. Check that /api/predictions/generate is implemented and the backend is running.';
      els.error.className = 'alert alert-error';
      els.error.classList.remove('hidden');
      toast(err.message || 'Prediction failed', 'error');
    }
  }finally{
    generating=false;
    els.predictBtn.disabled=false;
    els.predictBtn.innerHTML = '<i data-lucide="wand-2"></i> Predict Tomorrow’s Demand';
    els.loading.classList.add('hidden');
    if (window.lucide) lucide.createIcons();
  }
}

// ---------- Chart ----------
function renderPredictionChart(predictions){
  const canvas = document.getElementById('predictionChart');
  if (!canvas || !window.Chart) return;
  if (predictionChart) predictionChart.destroy();
  const labels = predictions.map(p=>p.bentoName || '#'+p.bentoId);
  const shortLabels = labels.map(n => n.length>16 ? n.slice(0,15)+'…' : n);
  const demand = predictions.map(p=>p.predictedDemand);
  const prod = predictions.map(p=>p.recommendedProduction);
  const waste = predictions.map(p=>p.estimatedWaste);

  predictionChart = new Chart(canvas, {
    type: 'bar',
    data: {
      labels: shortLabels,
      datasets: [
        { label: 'Predicted demand', data: demand, backgroundColor: 'rgba(26,122,76,0.92)', borderColor: '#1a7a4c', borderWidth: 1, borderRadius: 8, barPercentage: 0.68 },
        { label: 'Recommended production', data: prod, backgroundColor: 'rgba(15,118,110,0.85)', borderColor: '#0f766e', borderWidth: 1, borderRadius: 8, barPercentage: 0.68 },
        { label: 'Estimated waste', data: waste, backgroundColor: 'rgba(217,119,6,0.88)', borderColor: '#d97706', borderWidth: 1, borderRadius: 8, barPercentage: 0.68 },
      ]
    },
    options: {
      responsive: true, maintainAspectRatio: false,
      interaction: { intersect:false, mode:'index' },
      plugins: {
        legend: { position:'bottom', labels:{ usePointStyle:true, pointStyle:'circle', padding:16, font:{family:'Inter',size:11,weight:'600'}, color:'#4a5a52'} },
        tooltip: {
          backgroundColor:'#0d1b12', titleColor:'#fff', bodyColor:'#d7e8dd', borderColor:'rgba(255,255,255,0.08)', borderWidth:1, padding:10, cornerRadius:10, displayColors:true,
          callbacks:{ title:(items)=> labels[items[0].dataIndex] }
        }
      },
      scales: {
        x:{ grid:{display:false}, ticks:{ color:'#8a9a92', font:{size:11,weight:'500'}, maxRotation:18 }, border:{display:false} },
        y:{ beginAtZero:true, grid:{ color:'rgba(227,233,227,0.9)' }, ticks:{ color:'#8a9a92', precision:0 }, border:{display:false} }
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
    console.log('[predictions] history', list.length);
    renderHistory(list);
  }catch(err){
    console.warn('[predictions] history failed', err);
    if (API.isDemoMode()) {
      const demoHist = [...API.DEMO_PREDICTION_HISTORY];
      State.predictionHistory = demoHist;
      renderHistory(demoHist, true);
      els.historyError.innerHTML = `Backend history unavailable — showing <strong>demo history</strong>.`;
      els.historyError.className = 'alert alert-info';
      els.historyError.classList.remove('hidden');
    } else {
      State.predictionHistory = [];
      renderHistory([]);
      els.historyError.textContent = err.message || 'Failed to load prediction history.';
      els.historyError.className = 'alert alert-error';
      els.historyError.classList.remove('hidden');
    }
  }finally{
    els.historyLoading.classList.add('hidden');
  }
}

function renderHistory(list, isDemo=false){
  if (!list.length){
    els.historyEmpty.classList.remove('hidden');
    els.historyList.innerHTML='';
    return;
  }
  els.historyEmpty.classList.add('hidden');
  // sort newest first by predictionDate
  const sorted = [...list].sort((a,b)=> (b.predictionDate||'').localeCompare(a.predictionDate||''));
  els.historyList.innerHTML = sorted.map(entry => {
    const preds = entry.predictions || [];
    const totalD = preds.reduce((a,p)=>a+Number(p.predictedDemand||0),0);
    const totalP = preds.reduce((a,p)=>a+Number(p.recommendedProduction||0),0);
    const totalW = preds.reduce((a,p)=>a+Number(p.estimatedWaste||0),0);
    return `
      <div class="history-item">
        <div class="history-head">
          <span class="history-date"><i data-lucide="calendar"></i> ${escapeHtml(entry.predictionDate||'—')} ${isDemo ? '<span style="font-weight:600;font-size:10px;background:#fef3c7;border:1px solid #fde68a;padding:2px 6px;border-radius:99px;color:#92400e;margin-left:6px">demo</span>' : ''}</span>
          <span class="history-meta">Demand ${totalD} · Production ${totalP} · Waste ${totalW} · ${preds.length} types</span>
        </div>
        <div class="history-table">
          <table>
            <thead><tr><th>Bento</th><th>Demand</th><th>Production</th><th>Waste</th></tr></thead>
            <tbody>
              ${preds.map(p=>`
                <tr>
                  <td>${escapeHtml(p.bentoName||'#'+p.bentoId)}</td>
                  <td class="mono">${p.predictedDemand}</td>
                  <td class="mono">${p.recommendedProduction}</td>
                  <td class="mono">${p.estimatedWaste}</td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }).join('');
  if (window.lucide) lucide.createIcons();
}
