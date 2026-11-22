// Zero-dependency server: static files, Yahoo Finance proxy (free, no key), and state persistence.
const http = require('http');
const fs = require('fs');
const path = require('path');

const PORT = process.env.PORT || 3000;
const PUBLIC = path.join(__dirname, 'public');
const STATE_FILE = path.join(__dirname, 'data', 'state.json');
const DEFAULT_STATE = { tickers: ['AAPL', 'MSFT', 'GOOGL'], range: '1mo', theme: null };

// range key -> Yahoo query params
const DAY = 86400;
const RANGES = {
  '1d': { range: '1d', interval: '5m' },
  '1w': { range: '5d', interval: '15m' },
  '1mo': { span: 31 * DAY, interval: '1d' },
  '3mo': { span: 92 * DAY, interval: '1d' },
  '6mo': { span: 183 * DAY, interval: '1d' },
  '1y': { span: 365 * DAY, interval: '1d' },
  '3y': { span: 3 * 365 * DAY, interval: '1wk' },
};

const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml' };
const cache = new Map(); // key -> {t, body}
const CACHE_MS = 60_000;

function send(res, code, body, type = 'application/json') {
  res.writeHead(code, { 'Content-Type': type });
  res.end(typeof body === 'string' || Buffer.isBuffer(body) ? body : JSON.stringify(body));
}

function readState() {
  try { return { ...DEFAULT_STATE, ...JSON.parse(fs.readFileSync(STATE_FILE, 'utf8')) }; }
  catch { return { ...DEFAULT_STATE }; }
}

function writeState(s) {
  fs.mkdirSync(path.dirname(STATE_FILE), { recursive: true });
  fs.writeFileSync(STATE_FILE, JSON.stringify(s, null, 2));
}

async function fetchChart(symbol, rangeKey) {
  const cfg = RANGES[rangeKey];
  const key = `${symbol}|${rangeKey}`;
  const hit = cache.get(key);
  if (hit && Date.now() - hit.t < CACHE_MS) return hit.body;

  const q = new URLSearchParams({ interval: cfg.interval });
  if (cfg.range) q.set('range', cfg.range);
  else {
    const now = Math.floor(Date.now() / 1000);
    q.set('period1', now - cfg.span);
    q.set('period2', now);
  }
  const url = `https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(symbol)}?${q}`;
  const r = await fetch(url, { headers: { 'User-Agent': 'Mozilla/5.0' } });
  const json = await r.json();
  const result = json?.chart?.result?.[0];
  if (!result) throw new Error(json?.chart?.error?.description || 'Unknown ticker');

  const ts = result.timestamp || [];
  const closes = result.indicators.quote[0].close || [];
  const points = [];
  ts.forEach((t, i) => { if (closes[i] != null) points.push([t, closes[i]]); });
  if (points.length < 2) throw new Error('No data');

  const m = result.meta;
  const body = {
    symbol: m.symbol,
    name: m.longName || m.shortName || m.symbol,
    currency: m.currency,
    price: m.regularMarketPrice,
    // For 1d the baseline is the previous close; otherwise the first point in the range.
    base: rangeKey === '1d' && m.chartPreviousClose ? m.chartPreviousClose : points[0][1],
    points,
  };
  cache.set(key, { t: Date.now(), body });
  return body;
}

async function handle(req, res) {
  const url = new URL(req.url, 'http://localhost');

  if (url.pathname === '/api/state') {
    if (req.method === 'GET') return send(res, 200, readState());
    if (req.method === 'PUT') {
      let raw = '';
      for await (const c of req) raw += c;
      try {
        const b = JSON.parse(raw);
        if (!Array.isArray(b.tickers) || !b.tickers.every(t => typeof t === 'string')) throw 0;
        writeState({ tickers: b.tickers, range: RANGES[b.range] ? b.range : '1mo', theme: b.theme === 'light' || b.theme === 'dark' ? b.theme : null });
        return send(res, 200, { ok: true });
      } catch { return send(res, 400, { error: 'Bad state' }); }
    }
    return send(res, 405, { error: 'Method not allowed' });
  }

  if (url.pathname === '/api/chart') {
    const symbol = (url.searchParams.get('symbol') || '').toUpperCase();
    const range = url.searchParams.get('range');
    if (!/^[A-Z0-9.\-^=]{1,15}$/.test(symbol) || !RANGES[range]) return send(res, 400, { error: 'Bad request' });
    try { return send(res, 200, await fetchChart(symbol, range)); }
    catch (e) { return send(res, 404, { error: e.message }); }
  }

  // static
  const rel = url.pathname === '/' ? 'index.html' : url.pathname.slice(1);
  const file = path.join(PUBLIC, rel);
  if (!file.startsWith(PUBLIC + path.sep)) return send(res, 403, 'Forbidden', 'text/plain');
  fs.readFile(file, (err, data) => {
    if (err) return send(res, 404, 'Not found', 'text/plain');
    send(res, 200, data, TYPES[path.extname(file)] || 'application/octet-stream');
  });
}

http.createServer((req, res) => handle(req, res).catch(e => send(res, 500, { error: e.message })))
  .listen(PORT, () => console.log(`Dashboard running at http://localhost:${PORT}`));
