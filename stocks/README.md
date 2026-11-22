# Stock Dashboard

A single-page dashboard for tracking stocks. Add companies by ticker, see a price chart for each, and switch between time ranges. Charts are green when the price is up over the period and red when it is down.

## Features

- Add and remove companies by ticker (e.g. `AAPL`, `VUSA.L`, `^SPX`)
- Ranges: 1D, 1W, 1M, 3M, 6M, 1Y, 3Y
- Drag cards to reorder them
- Light and dark mode
- Dashboard (tickers, order, range, theme) is saved and restored on reload
- Free data from Yahoo Finance's public chart endpoint (no API key)

## Requirements

- Node.js 18 or newer (uses the built-in `fetch`)

There are no dependencies and no build step, so there is no `npm install`.

## Run

```bash
node server.js
```

Then open <http://localhost:3000>.

To use a different port:

```bash
PORT=8080 node server.js
```

## Project layout

```
server.js         Static file server, Yahoo Finance proxy, state persistence
public/
  index.html      Page shell
  app.js          Dashboard logic, SVG charts, drag-and-drop
  style.css       Styles and light/dark themes
data/state.json   Saved dashboard (created on first change)
```

## How it works

- The browser can't call Yahoo Finance directly (CORS), so `server.js` proxies requests at `/api/chart?symbol=…&range=…` and caches each result for 60 seconds.
- Dashboard state is stored on the server in `data/state.json` through `/api/state`. To reset the dashboard, delete that file.
- The theme is also kept in `localStorage` so the right theme applies before the page paints.

## Notes

- Yahoo's endpoint is unofficial, so it could change or rate-limit requests.
- Data is not real time; it refreshes when you load the page or change the range.
