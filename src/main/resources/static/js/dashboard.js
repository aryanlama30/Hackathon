/* dashboard.js — Stats + Charts */
import * as API from './api.js';
import { State } from './app.js';

let salesChart = null;
let wasteChart = null;
let predictedChart = null;

// Elements
const els = {
  sold: document.getElementById('statSold'),
  wasted: document.getElementById('statWasted'),
  wastePct: document.getElementById('statWastePct'),
  activeTypes: document.getElementById('statActiveTypes'),
  predicted: document.getElementById('statPredicted'),

  soldMeta: document.getElementById('statSoldMeta'),
  wastedMeta: document.getElementById('statWastedMeta'),
  wastePctMeta: document.getElementById('statWastePctMeta'),
  activeTypesMeta: document.getElementById('statActiveTypesMeta'),
  predictedMeta: document.getElementById('statPredictedMeta'),

  salesEmpty: document.getElementById('salesTrendEmpty'),
  wasteEmpty: document.getElementById('wasteTrendEmpty'),
  predictedEmpty: document.getElementById('predictedDemandEmpty'),
};

function last7Days() {
  const out = [];
  for (let i = 6; i >= 0; i--) {
    const d = new Date();
    d.setDate(d.getDate() - i);
    out.push(d.toISOString().slice(0,10));
  }
  return out;
}
function shortLabel(iso) {
  const d = new Date(iso + 'T12:00:00');
  return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

function aggregateSalesByDay(sales, days) {
  const map = new Map(days.map(d => [d, { sold: 0, wasted: 0, produced: 0 }]));
  for (const s of sales) {
    if (!map.has(s.date)) continue;
    const cur = map.get(s.date);
    cur.sold += Number(s.quantitySold || 0);
    cur.wasted += Number(s.quantityWasted || 0);
    cur.produced += Number(s.quantityProduced || 0);
  }
  return days.map(d => ({ date: d, ...map.get(d) }));
}

function computeTodayStats(sales) {
  const today = API.todayISO();
  const todays = sales.filter(s => s.date === today);
  const sold = todays.reduce((a, s) => a + Number(s.quantitySold || 0), 0);
  const wasted = todays.reduce((a, s) => a + Number(s.quantityWasted || 0), 0);
  const produced = todays.reduce((a, s) => a + Number(s.quantityProduced || 0), 0);
  const wastePct = produced > 0 ? (wasted / produced) * 100 : null;
  return { sold, wasted, produced, wastePct, count: todays.length };
}

function renderStatCards() {
  const sales = State.sales || [];
  const bentos = State.bentos || [];
  const activeTypes = bentos.filter(b => b.active !== false).length;

  // Active types — always from real bentos
  els.activeTypes.textContent = bentos.length ? String(activeTypes) : '—';
  els.activeTypesMeta.textContent = bentos.length ? `${bentos.length} total · ${bentos.length - activeTypes} inactive` : 'No bento data';

  if (!sales.length) {
    els.sold.textContent = '—';
    els.wasted.textContent = '—';
    els.wastePct.textContent = '—';
    els.soldMeta.textContent = 'No sales data for today';
    els.wastedMeta.textContent = 'No sales data for today';
    els.wastePctMeta.textContent = 'Add sales to compute waste %';
    document.getElementById('dashWastePctBadge').textContent = 'no data';
    document.getElementById('dashWastePctBadge').style.background = '';
    return;
  }

  const today = computeTodayStats(sales);
  els.sold.textContent = String(today.sold);
  els.wasted.textContent = String(today.wasted);
  els.soldMeta.textContent = today.count ? `${today.count} record(s) today · ${today.produced} produced` : 'No records for today';
  els.wastedMeta.textContent = today.count ? `${today.produced} produced today` : 'No records for today';

  if (today.wastePct == null) {
    els.wastePct.textContent = '—';
    els.wastePctMeta.textContent = 'No production today';
    document.getElementById('dashWastePctBadge').textContent = 'no data';
  } else {
    els.wastePct.textContent = today.wastePct.toFixed(1) + '%';
    els.wastePctMeta.textContent = `${today.wasted} wasted ÷ ${today.produced} produced`;
    const badge = document.getElementById('dashWastePctBadge');
    if (today.wastePct > 15) { badge.textContent = 'high waste'; badge.style.background = '#fef2f2'; badge.style.color = '#991b1b'; }
    else if (today.wastePct > 7) { badge.textContent = 'moderate'; badge.style.background = '#fffbeb'; badge.style.color = '#92400e'; }
    else { badge.textContent = 'low waste'; badge.style.background = '#ecfdf5'; badge.style.color = '#065f46'; }
  }

  // Predicted — from latest prediction (demand range)
  const lp = State.latestPrediction;
  if (lp && lp.predictions && lp.predictions.length) {
    const totalMin = lp.predictions.reduce((a, p) => a + Number(p.predictedDemandMin ?? p.predictedDemand ?? 0), 0);
    const totalMax = lp.predictions.reduce((a, p) => a + Number(p.predictedDemandMax ?? p.predictedDemand ?? 0), 0);
    els.predicted.textContent = `${totalMin} – ${totalMax}`;
    els.predictedMeta.textContent = `${lp.predictionDate} · ${lp.predictions.length} bento types`;
  } else {
    els.predicted.textContent = '—';
    els.predictedMeta.textContent = 'No prediction available';
  }
}

// ---------- Chart.js helpers ----------
const PALETTE = {
  green: '#1a7a4c',
  greenLight: 'rgba(26,122,76,0.12)',
  amber: '#d97706',
  amberLight: 'rgba(217,119,6,0.10)',
  teal: '#0f766e',
  coral: '#dc2626',
  mint: '#229a5e',
};

function ensureChartJs() {
  if (!window.Chart) {
    console.warn('[dashboard] Chart.js not loaded');
    return false;
  }
  return true;
}

function renderSalesChart() {
  if (!ensureChartJs()) return;
  const sales = State.sales || [];
  const days = last7Days();
  const agg = aggregateSalesByDay(sales, days);
  const labels = days.map(shortLabel);
  const soldData = agg.map(a => a.sold);
  const hasAny = soldData.some(v => v > 0);

  els.salesEmpty.classList.toggle('hidden', hasAny);
  const canvas = document.getElementById('salesTrendChart');
  canvas.style.display = hasAny ? 'block' : 'none';
  if (!hasAny) return;

  if (salesChart) salesChart.destroy();
  salesChart = new Chart(canvas, {
    type: 'line',
    data: {
      labels,
      datasets: [{
        label: 'Sold',
        data: soldData,
        borderColor: PALETTE.green,
        backgroundColor: PALETTE.greenLight,
        fill: true,
        tension: 0.35,
        borderWidth: 2.2,
        pointRadius: 3.5,
        pointHoverRadius: 5,
        pointBackgroundColor: PALETTE.green,
      }]
    },
    options: chartOptions('Units sold')
  });
}

function renderWasteChart() {
  if (!ensureChartJs()) return;
  const sales = State.sales || [];
  const days = last7Days();
  const agg = aggregateSalesByDay(sales, days);
  const labels = days.map(shortLabel);
  const wastedData = agg.map(a => a.wasted);
  const hasAny = wastedData.some(v => v > 0);

  els.wasteEmpty.classList.toggle('hidden', hasAny);
  const canvas = document.getElementById('wasteTrendChart');
  canvas.style.display = hasAny ? 'block' : 'none';
  if (!hasAny) return;

  if (wasteChart) wasteChart.destroy();
  wasteChart = new Chart(canvas, {
    type: 'bar',
    data: {
      labels,
      datasets: [{
        label: 'Wasted',
        data: wastedData,
        backgroundColor: 'rgba(217,119,6,0.85)',
        borderColor: '#d97706',
        borderWidth: 1,
        borderRadius: 8,
        barPercentage: 0.62,
      }]
    },
    options: chartOptions('Units wasted', true)
  });
}

function renderPredictedChart() {
  if (!ensureChartJs()) return;
  const lp = State.latestPrediction;
  const canvas = document.getElementById('predictedDemandChart');

  if (!lp || !lp.predictions || !lp.predictions.length) {
    els.predictedEmpty.classList.remove('hidden');
    canvas.style.display = 'none';
    if (predictedChart) { predictedChart.destroy(); predictedChart = null; }
    return;
  }
  els.predictedEmpty.classList.add('hidden');
  canvas.style.display = 'block';
  drawPredicted(canvas, lp.predictions);
}

const CONFIDENCE_COLORS = {
  HIGH: { bg: 'rgba(26,122,76,0.92)', border: '#1a7a4c' },
  MEDIUM: { bg: 'rgba(217,119,6,0.92)', border: '#d97706' },
  LOW: { bg: 'rgba(220,38,38,0.92)', border: '#dc2626' },
};

function drawPredicted(canvas, predictions) {
  if (predictedChart) predictedChart.destroy();
  const labels = predictions.map(p => p.bentoName);
  const ranges = predictions.map(p => [
    Number(p.predictedDemandMin ?? p.predictedDemand ?? 0),
    Number(p.predictedDemandMax ?? p.predictedDemand ?? 0),
  ]);
  const bgColors = predictions.map(p => (CONFIDENCE_COLORS[(p.confidence || '').toUpperCase()] || CONFIDENCE_COLORS.LOW).bg);
  const borderColors = predictions.map(p => (CONFIDENCE_COLORS[(p.confidence || '').toUpperCase()] || CONFIDENCE_COLORS.LOW).border);

  // truncate long labels for x-axis
  const shortLabels = labels.map(n => n.length > 18 ? n.slice(0,17) + '…' : n);

  predictedChart = new Chart(canvas, {
    type: 'bar',
    data: {
      labels: shortLabels,
      datasets: [
        { label: 'Predicted demand range', data: ranges, backgroundColor: bgColors, borderColor: borderColors, borderWidth: 1, borderRadius: 8, barPercentage: 0.6 },
      ]
    },
    options: {
      responsive: true, maintainAspectRatio: false,
      interaction: { intersect: false, mode: 'index' },
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0d1b12', titleColor: '#fff', bodyColor: '#d7e8dd', borderColor: 'rgba(255,255,255,0.08)', borderWidth: 1,
          padding: 10, cornerRadius: 10, displayColors: true,
          callbacks: {
            title: (items) => labels[items[0].dataIndex],
            label: (item) => {
              const p = predictions[item.dataIndex];
              const min = Number(p.predictedDemandMin ?? p.predictedDemand ?? 0);
              const max = Number(p.predictedDemandMax ?? p.predictedDemand ?? 0);
              return `Predicted: ${min} – ${max} units · ${(p.confidence || 'LOW').toUpperCase()}`;
            },
          }
        }
      },
      scales: {
        x: { grid: { display: false }, ticks: { color: '#8a9a92', font: { size: 11, weight: '500' }, maxRotation: 22 }, border: { display: false } },
        y: { beginAtZero: true, grid: { color: 'rgba(227,233,227,0.9)' }, ticks: { color: '#8a9a92', precision: 0 }, border: { display: false } }
      }
    }
  });
}

function chartOptions(yLabel, isBar = false) {
  return {
    responsive: true, maintainAspectRatio: false,
    interaction: { intersect: false, mode: 'index' },
    plugins: {
      legend: { display: false },
      tooltip: {
        backgroundColor: '#0d1b12', titleColor: '#fff', bodyColor: '#d7e8dd', borderColor: 'rgba(255,255,255,0.08)', borderWidth: 1,
        padding: 10, cornerRadius: 10, displayColors: true,
      }
    },
    scales: {
      x: { grid: { display: false }, ticks: { color: '#8a9a92', font: { size: 11, weight: '500' } }, border: { display: false } },
      y: { beginAtZero: true, grid: { color: 'rgba(227,233,227,0.9)' }, ticks: { color: '#8a9a92', precision: 0 }, border: { display: false }, title: { display: false, text: yLabel } }
    }
  };
}

export function refreshDashboard() {
  renderStatCards();
  renderSalesChart();
  renderWasteChart();
  renderPredictedChart();
}

export function initDashboard() {
  window.addEventListener('resize', () => {
    // Chart.js handles resize, but re-render if canvas hidden→visible transitions needed
  });
}
