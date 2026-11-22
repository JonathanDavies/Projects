const RANGES = [['1d', '1D'], ['1w', '1W'], ['1mo', '1M'], ['3mo', '3M'], ['6mo', '6M'], ['1y', '1Y'], ['3y', '3Y']];

const state = { tickers: [], range: '1mo', theme: document.documentElement.dataset.theme };
const $ = id => document.getElementById(id);
const grid = $('grid'), msg = $('msg');

async function save() {
  try { localStorage.setItem('theme', state.theme); } catch {}
  await fetch('/api/state', { method: 'PUT', body: JSON.stringify(state) });
}

function showMsg(t) { msg.textContent = t; if (t) setTimeout(() => msg.textContent === t && (msg.textContent = ''), 4000); }

// ---- header controls ----
function renderRanges() {
  $('ranges').innerHTML = '';
  for (const [key, label] of RANGES) {
    const b = document.createElement('button');
    b.textContent = label;
    b.className = key === state.range ? 'active' : '';
    b.onclick = () => { state.range = key; renderRanges(); save(); loadAll(); };
    $('ranges').append(b);
  }
}

function applyTheme() {
  document.documentElement.dataset.theme = state.theme;
  $('theme').textContent = state.theme === 'dark' ? '☀ Light' : '☾ Dark';
}
$('theme').onclick = () => { state.theme = state.theme === 'dark' ? 'light' : 'dark'; applyTheme(); save(); };

$('add-form').onsubmit = async e => {
  e.preventDefault();
  const sym = $('ticker').value.trim().toUpperCase();
  if (!sym) return;
  if (state.tickers.includes(sym)) return showMsg(`${sym} is already on the dashboard`);
  const card = makeCard(sym);
  grid.prepend(card);
  const ok = await loadCard(card, sym);
  if (!ok) { card.remove(); return showMsg(`Couldn't find data for "${sym}"`); }
  state.tickers.unshift(sym);
  $('ticker').value = '';
  save();
};

// ---- cards ----
function makeCard(sym) {
  const card = document.createElement('section');
  card.className = 'card';
  card.dataset.sym = sym;
  card.draggable = true;
  card.innerHTML = `<button class="remove" title="Remove ${sym}" aria-label="Remove ${sym}">×</button>
    <div class="top"><div><div class="sym">${sym}</div><div class="name"></div></div>
    <div class="price"><div class="p"></div><div class="chg"></div></div></div>
    <div class="chart"><div class="status">Loading…</div></div>`;
  card.querySelector('.remove').onclick = () => {
    state.tickers = state.tickers.filter(t => t !== sym);
    card.remove();
    save();
  };
  return card;
}

async function loadCard(card, sym) {
  const chart = card.querySelector('.chart');
  try {
    const r = await fetch(`/api/chart?symbol=${encodeURIComponent(sym)}&range=${state.range}`);
    const d = await r.json();
    if (!r.ok) throw new Error(d.error);
    if (card.dataset.sym !== sym) return true;
    render(card, d);
    return true;
  } catch (e) {
    chart.innerHTML = `<div class="status">Failed to load</div>`;
    return false;
  }
}

function loadAll() {
  for (const card of grid.children) {
    card.querySelector('.chart').innerHTML = '<div class="status">Loading…</div>';
    loadCard(card, card.dataset.sym);
  }
}

const fmtMoney = (v, cur) => v.toLocaleString(undefined, { style: 'currency', currency: cur || 'USD' });

function fmtTime(t) {
  const d = new Date(t * 1000);
  if (state.range === '1d') return d.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  if (state.range === '1w') return d.toLocaleString([], { weekday: 'short', hour: 'numeric', minute: '2-digit' });
  return d.toLocaleDateString([], { month: 'short', day: 'numeric', year: state.range === '3y' || state.range === '1y' ? '2-digit' : undefined });
}

function render(card, d) {
  const last = d.points[d.points.length - 1][1];
  const change = last - d.base;
  const pct = (change / d.base) * 100;
  const up = change >= 0;
  const cls = up ? 'up' : 'down';

  card.querySelector('.name').textContent = d.name;
  card.querySelector('.name').title = d.name;
  card.querySelector('.p').textContent = fmtMoney(last, d.currency);
  const chg = card.querySelector('.chg');
  chg.className = `chg ${cls}`;
  chg.textContent = `${up ? '▲' : '▼'} ${Math.abs(change).toFixed(2)} (${up ? '+' : '-'}${Math.abs(pct).toFixed(2)}%)`;

  // SVG line chart
  const W = 400, H = 170, padL = 4, padR = 46, padT = 6, padB = 16;
  const pts = d.points;
  const t0 = pts[0][0], t1 = pts[pts.length - 1][0];
  let lo = Math.min(...pts.map(p => p[1])), hi = Math.max(...pts.map(p => p[1]));
  if (lo === hi) { lo -= 1; hi += 1; }
  const x = t => padL + ((t - t0) / (t1 - t0 || 1)) * (W - padL - padR);
  const y = v => padT + (1 - (v - lo) / (hi - lo)) * (H - padT - padB);
  const line = pts.map((p, i) => `${i ? 'L' : 'M'}${x(p[0]).toFixed(1)},${y(p[1]).toFixed(1)}`).join('');
  const area = `${line}L${x(t1).toFixed(1)},${H - padB}L${x(t0).toFixed(1)},${H - padB}Z`;
  const gid = `g${d.symbol.replace(/\W/g, '')}`;
  const ticks = [0, 0.5, 1].map(f => lo + (hi - lo) * f);

  const wrap = card.querySelector('.chart');
  wrap.style.color = `var(--${cls})`;
  wrap.innerHTML = `<svg viewBox="0 0 ${W} ${H}" preserveAspectRatio="none">
    <defs><linearGradient id="${gid}" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="currentColor" stop-opacity=".25"/><stop offset="1" stop-color="currentColor" stop-opacity="0"/>
    </linearGradient></defs>
    ${ticks.map(v => `<line class="grid-line" x1="${padL}" x2="${W - padR}" y1="${y(v)}" y2="${y(v)}"/>
      <text class="axis" x="${W - padR + 4}" y="${y(v) + 3}">${v.toFixed(2)}</text>`).join('')}
    <path d="${area}" fill="url(#${gid})"/>
    <path d="${line}" fill="none" stroke="currentColor" stroke-width="1.8" vector-effect="non-scaling-stroke" stroke-linejoin="round"/>
    <text class="axis" x="${padL}" y="${H - 3}">${fmtTime(t0)}</text>
    <text class="axis" x="${W - padR}" y="${H - 3}" text-anchor="end">${fmtTime(t1)}</text>
  </svg>`;

  // hover tooltip (nearest point)
  const tip = document.createElement('div');
  tip.className = 'tip';
  tip.hidden = true;
  wrap.style.position = 'relative';
  wrap.append(tip);
  wrap.onmousemove = e => {
    const rect = wrap.getBoundingClientRect();
    const t = t0 + (((e.clientX - rect.left) / rect.width) * W - padL) / (W - padL - padR) * (t1 - t0);
    let best = pts[0];
    for (const p of pts) if (Math.abs(p[0] - t) < Math.abs(best[0] - t)) best = p;
    tip.hidden = false;
    tip.textContent = `${fmtMoney(best[1], d.currency)} · ${fmtTime(best[0])}`;
    tip.style.left = `${Math.min(Math.max((x(best[0]) / W) * rect.width, 60), rect.width - 60)}px`;
    tip.style.top = '0px';
  };
  wrap.onmouseleave = () => (tip.hidden = true);
}

// ---- drag to reorder ----
let dragging = null;
grid.addEventListener('dragstart', e => {
  dragging = e.target.closest('.card');
  if (!dragging) return;
  e.dataTransfer.effectAllowed = 'move';
  e.dataTransfer.setData('text/plain', dragging.dataset.sym);
  requestAnimationFrame(() => dragging.classList.add('dragging'));
});
grid.addEventListener('dragover', e => {
  if (!dragging) return;
  e.preventDefault();
  const over = e.target.closest('.card');
  if (!over || over === dragging) return;
  const r = over.getBoundingClientRect();
  const before = e.clientX < r.left + r.width / 2;
  grid.insertBefore(dragging, before ? over : over.nextSibling);
});
grid.addEventListener('drop', e => e.preventDefault());
grid.addEventListener('dragend', () => {
  if (!dragging) return;
  dragging.classList.remove('dragging');
  dragging = null;
  state.tickers = [...grid.children].map(c => c.dataset.sym);
  save();
});

// ---- init ----
async function init() {
  const saved = await fetch('/api/state').then(r => r.json()).catch(() => ({}));
  state.tickers = saved.tickers || [];
  state.range = saved.range || '1mo';
  if (saved.theme) state.theme = saved.theme;
  applyTheme();
  renderRanges();
  for (const sym of state.tickers) grid.append(makeCard(sym));
  loadAll();
}
init();
