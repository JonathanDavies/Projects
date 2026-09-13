(() => {
  'use strict';

  // ---------- Constants ----------
  const COLS = 10;
  const ROWS = 20;
  const BLOCK = 30;

  const COLORS = {
    I: '#4dd8e6',
    J: '#4d6bff',
    L: '#ff9f43',
    O: '#f7d716',
    S: '#4ddb6a',
    T: '#c24dff',
    Z: '#ff4d6a',
  };

  // Shapes given as NxN grids (rotation state 0). Rotation is computed
  // on the fly by rotating the grid 90 degrees clockwise / counter-clockwise.
  const SHAPES = {
    I: [
      [0, 0, 0, 0],
      [1, 1, 1, 1],
      [0, 0, 0, 0],
      [0, 0, 0, 0],
    ],
    J: [
      [1, 0, 0],
      [1, 1, 1],
      [0, 0, 0],
    ],
    L: [
      [0, 0, 1],
      [1, 1, 1],
      [0, 0, 0],
    ],
    O: [
      [1, 1],
      [1, 1],
    ],
    S: [
      [0, 1, 1],
      [1, 1, 0],
      [0, 0, 0],
    ],
    T: [
      [0, 1, 0],
      [1, 1, 1],
      [0, 0, 0],
    ],
    Z: [
      [1, 1, 0],
      [0, 1, 1],
      [0, 0, 0],
    ],
  };

  const LEVEL_SPEED = (level) => Math.max(80, 1000 - (level - 1) * 80);

  // ---------- Canvas setup ----------
  const boardCanvas = document.getElementById('board');
  const boardCtx = boardCanvas.getContext('2d');
  const nextCanvas = document.getElementById('next');
  const nextCtx = nextCanvas.getContext('2d');
  const holdCanvas = document.getElementById('hold');
  const holdCtx = holdCanvas.getContext('2d');

  const scoreEl = document.getElementById('score');
  const linesEl = document.getElementById('lines');
  const levelEl = document.getElementById('level');
  const overlay = document.getElementById('overlay');
  const overlayTitle = document.getElementById('overlay-title');
  const overlaySub = document.getElementById('overlay-sub');

  const holdBox = document.getElementById('hold-box');
  const nextBox = document.getElementById('next-box');
  const toggleNextEl = document.getElementById('toggle-next');
  const toggleHoldEl = document.getElementById('toggle-hold');
  const toggleGhostEl = document.getElementById('toggle-ghost');

  // ---------- Settings ----------
  const SETTINGS_KEY = 'tetris-settings';
  const defaultSettings = { showNext: true, showHold: true, showGhost: true };
  let settings = { ...defaultSettings };
  try {
    const saved = JSON.parse(localStorage.getItem(SETTINGS_KEY));
    if (saved) settings = { ...defaultSettings, ...saved };
  } catch (err) {
    settings = { ...defaultSettings };
  }

  function saveSettings() {
    try {
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
    } catch (err) {
      // ignore storage errors (e.g. private browsing)
    }
  }

  function applySettings() {
    toggleNextEl.checked = settings.showNext;
    toggleHoldEl.checked = settings.showHold;
    toggleGhostEl.checked = settings.showGhost;
    nextBox.classList.toggle('hidden', !settings.showNext);
    holdBox.classList.toggle('hidden', !settings.showHold);
  }

  toggleNextEl.addEventListener('change', () => {
    settings.showNext = toggleNextEl.checked;
    nextBox.classList.toggle('hidden', !settings.showNext);
    saveSettings();
  });
  toggleHoldEl.addEventListener('change', () => {
    settings.showHold = toggleHoldEl.checked;
    holdBox.classList.toggle('hidden', !settings.showHold);
    saveSettings();
  });
  toggleGhostEl.addEventListener('change', () => {
    settings.showGhost = toggleGhostEl.checked;
    saveSettings();
  });

  // ---------- Theme ----------
  const THEME_KEY = 'tetris-theme';
  const themeToggleEl = document.getElementById('theme-toggle');
  const BOARD_THEME = {
    dark: { bg: '#05060c', grid: 'rgba(255,255,255,0.05)', ghostAlpha: 0.25 },
    light: { bg: '#eceef8', grid: 'rgba(35,38,64,0.08)', ghostAlpha: 0.35 },
  };
  let theme = 'dark';
  try {
    const savedTheme = localStorage.getItem(THEME_KEY);
    if (savedTheme === 'light' || savedTheme === 'dark') theme = savedTheme;
  } catch (err) {
    theme = 'dark';
  }

  function boardTheme() {
    return BOARD_THEME[theme];
  }

  function applyTheme() {
    if (theme === 'light') {
      document.documentElement.setAttribute('data-theme', 'light');
    } else {
      document.documentElement.removeAttribute('data-theme');
    }
  }

  themeToggleEl.addEventListener('click', () => {
    theme = theme === 'dark' ? 'light' : 'dark';
    applyTheme();
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch (err) {
      // ignore storage errors (e.g. private browsing)
    }
  });

  // ---------- Helpers ----------
  function rotateMatrix(matrix, dir) {
    const n = matrix.length;
    const result = matrix.map((row) => row.slice());
    for (let y = 0; y < n; y++) {
      for (let x = 0; x < n; x++) {
        if (dir === 1) {
          result[x][n - 1 - y] = matrix[y][x];
        } else {
          result[n - 1 - x][y] = matrix[y][x];
        }
      }
    }
    return result;
  }

  function createGrid() {
    return Array.from({ length: ROWS }, () => Array(COLS).fill(null));
  }

  function randomBag() {
    const bag = Object.keys(SHAPES);
    for (let i = bag.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [bag[i], bag[j]] = [bag[j], bag[i]];
    }
    return bag;
  }

  function topFilledRow(matrix) {
    for (let y = 0; y < matrix.length; y++) {
      if (matrix[y].some((cell) => cell)) return y;
    }
    return 0;
  }

  function makePiece(type) {
    const matrix = SHAPES[type].map((row) => row.slice());
    return {
      type,
      matrix,
      x: Math.floor((COLS - matrix.length) / 2),
      y: -topFilledRow(matrix),
    };
  }

  // ---------- Game state ----------
  let grid = createGrid();
  let queue = [];
  let current = null;
  let hold = null;
  let canHold = true;
  let score = 0;
  let lines = 0;
  let level = 1;
  let dropCounter = 0;
  let dropInterval = LEVEL_SPEED(level);
  let lastTime = 0;
  let paused = false;
  let gameOver = false;
  let animationId = null;
  let clearingRows = [];
  let clearPhase = null; // null | 'flash' | 'fall'
  let clearTimer = 0;
  let fallShiftMap = null;
  const FLASH_DURATION = 220;
  const FALL_DURATION = 180;
  const easeOutCubic = (t) => 1 - Math.pow(1 - t, 3);

  function refillQueue() {
    if (queue.length < 7) {
      queue.push(...randomBag());
    }
  }

  function spawnPiece() {
    refillQueue();
    const type = queue.shift();
    const piece = makePiece(type);
    current = piece;
    canHold = true;
    if (collides(piece.matrix, piece.x, piece.y)) {
      triggerGameOver();
    }
  }

  function collides(matrix, offX, offY) {
    for (let y = 0; y < matrix.length; y++) {
      for (let x = 0; x < matrix[y].length; x++) {
        if (!matrix[y][x]) continue;
        const boardX = offX + x;
        const boardY = offY + y;
        if (boardX < 0 || boardX >= COLS || boardY >= ROWS) return true;
        if (boardY >= 0 && grid[boardY][boardX]) return true;
      }
    }
    return false;
  }

  function merge() {
    const { matrix, x: offX, y: offY, type } = current;
    for (let y = 0; y < matrix.length; y++) {
      for (let x = 0; x < matrix[y].length; x++) {
        if (matrix[y][x]) {
          const boardY = offY + y;
          const boardX = offX + x;
          if (boardY >= 0) grid[boardY][boardX] = type;
        }
      }
    }
  }

  function findFullRows() {
    const rows = [];
    for (let y = 0; y < ROWS; y++) {
      if (grid[y].every((cell) => cell)) rows.push(y);
    }
    return rows;
  }

  function clearRows(rows) {
    rows.sort((a, b) => a - b);
    for (const row of rows) {
      grid.splice(row, 1);
      grid.unshift(Array(COLS).fill(null));
    }
    const points = [0, 100, 300, 500, 800][rows.length] * level;
    score += points;
    lines += rows.length;
    const newLevel = Math.floor(lines / 10) + 1;
    if (newLevel !== level) {
      level = newLevel;
      dropInterval = LEVEL_SPEED(level);
    }
    updateStats();
  }

  function lockPiece() {
    merge();
    const fullRows = findFullRows();
    if (fullRows.length > 0) {
      clearingRows = fullRows;
      clearPhase = 'flash';
      clearTimer = FLASH_DURATION;
    } else {
      spawnPiece();
    }
  }

  function hardDrop() {
    if (gameOver || paused || clearingRows.length) return;
    let dist = 0;
    while (!collides(current.matrix, current.x, current.y + 1)) {
      current.y++;
      dist++;
    }
    score += dist * 2;
    updateStats();
    lockPiece();
    dropCounter = 0;
  }

  function softDrop() {
    if (gameOver || paused || clearingRows.length) return;
    if (!collides(current.matrix, current.x, current.y + 1)) {
      current.y++;
      score += 1;
      updateStats();
    } else {
      lockPiece();
    }
    dropCounter = 0;
  }

  function move(dir) {
    if (gameOver || paused || clearingRows.length) return;
    if (!collides(current.matrix, current.x + dir, current.y)) {
      current.x += dir;
    }
  }

  function rotate(dir) {
    if (gameOver || paused || clearingRows.length) return;
    const rotated = rotateMatrix(current.matrix, dir);
    const kicks = [0, -1, 1, -2, 2];
    for (const kick of kicks) {
      if (!collides(rotated, current.x + kick, current.y)) {
        current.matrix = rotated;
        current.x += kick;
        return;
      }
    }
  }

  function holdPiece() {
    if (gameOver || paused || clearingRows.length || !canHold || !settings.showHold) return;
    const type = current.type;
    if (hold) {
      current = makePiece(hold);
    } else {
      spawnPiece();
    }
    hold = type;
    canHold = false;
  }

  function triggerGameOver() {
    gameOver = true;
    overlay.classList.remove('hidden');
    overlayTitle.textContent = 'Game Over';
    overlaySub.textContent = 'Press Enter to restart';
  }

  function togglePause() {
    if (gameOver) return;
    paused = !paused;
    if (paused) {
      overlay.classList.remove('hidden');
      overlayTitle.textContent = 'Paused';
      overlaySub.textContent = 'Press P to resume';
    } else {
      overlay.classList.add('hidden');
    }
  }

  function restart() {
    grid = createGrid();
    queue = [];
    hold = null;
    canHold = true;
    score = 0;
    lines = 0;
    level = 1;
    dropInterval = LEVEL_SPEED(level);
    dropCounter = 0;
    paused = false;
    gameOver = false;
    clearingRows = [];
    clearPhase = null;
    clearTimer = 0;
    fallShiftMap = null;
    overlay.classList.add('hidden');
    updateStats();
    spawnPiece();
  }

  function updateStats() {
    scoreEl.textContent = score;
    linesEl.textContent = lines;
    levelEl.textContent = level;
  }

  // ---------- Drawing ----------
  function drawCell(ctx, x, y, color, size) {
    ctx.fillStyle = color;
    ctx.fillRect(x * size, y * size, size, size);
    ctx.strokeStyle = 'rgba(0,0,0,0.35)';
    ctx.lineWidth = 2;
    ctx.strokeRect(x * size + 1, y * size + 1, size - 2, size - 2);
    ctx.fillStyle = 'rgba(255,255,255,0.15)';
    ctx.fillRect(x * size, y * size, size, size * 0.25);
  }

  function ghostY() {
    let gy = current.y;
    while (!collides(current.matrix, current.x, gy + 1)) gy++;
    return gy;
  }

  function drawShrinkCell(ctx, x, y, color, size, progress) {
    const shrink = size * progress;
    const px = x * size + shrink / 2;
    const py = y * size;
    const w = Math.max(0, size - shrink);
    if (w <= 0) return;
    ctx.fillStyle = color;
    ctx.fillRect(px, py, w, size);
    ctx.fillStyle = 'rgba(255,255,255,0.2)';
    ctx.fillRect(px, py, w, size * 0.25);
  }

  function drawBoard() {
    boardCtx.fillStyle = boardTheme().bg;
    boardCtx.fillRect(0, 0, boardCanvas.width, boardCanvas.height);

    // grid lines
    boardCtx.strokeStyle = boardTheme().grid;
    for (let x = 0; x <= COLS; x++) {
      boardCtx.beginPath();
      boardCtx.moveTo(x * BLOCK, 0);
      boardCtx.lineTo(x * BLOCK, ROWS * BLOCK);
      boardCtx.stroke();
    }
    for (let y = 0; y <= ROWS; y++) {
      boardCtx.beginPath();
      boardCtx.moveTo(0, y * BLOCK);
      boardCtx.lineTo(COLS * BLOCK, y * BLOCK);
      boardCtx.stroke();
    }

    const flashProgress = clearPhase === 'flash' ? 1 - clearTimer / FLASH_DURATION : 0;
    const fallProgress = clearPhase === 'fall' ? easeOutCubic(1 - clearTimer / FALL_DURATION) : 0;

    for (let y = 0; y < ROWS; y++) {
      const isClearing = clearPhase && clearingRows.includes(y);

      if (isClearing) {
        if (clearPhase === 'flash') {
          for (let x = 0; x < COLS; x++) {
            const cell = grid[y][x];
            if (cell) drawShrinkCell(boardCtx, x, y, COLORS[cell], BLOCK, flashProgress);
          }
          boardCtx.fillStyle = `rgba(255,255,255,${0.55 * (1 - flashProgress)})`;
          boardCtx.fillRect(0, y * BLOCK, COLS * BLOCK, BLOCK);
        }
        // during the fall phase, cleared rows are already gone - skip
        continue;
      }

      const shift = clearPhase === 'fall' ? (fallShiftMap[y] || 0) : 0;
      const drawY = y + shift * fallProgress;
      for (let x = 0; x < COLS; x++) {
        const cell = grid[y][x];
        if (cell) drawCell(boardCtx, x, drawY, COLORS[cell], BLOCK);
      }
    }

    if (current && !gameOver && !clearPhase) {
      // ghost piece
      if (settings.showGhost) {
        const gy = ghostY();
        boardCtx.globalAlpha = boardTheme().ghostAlpha;
        forEachCell(current.matrix, (x, y) => {
          drawCell(boardCtx, current.x + x, gy + y, COLORS[current.type], BLOCK);
        });
        boardCtx.globalAlpha = 1;
      }

      // active piece
      forEachCell(current.matrix, (x, y) => {
        const boardY = current.y + y;
        if (boardY >= 0) drawCell(boardCtx, current.x + x, boardY, COLORS[current.type], BLOCK);
      });
    }
  }

  function forEachCell(matrix, cb) {
    for (let y = 0; y < matrix.length; y++) {
      for (let x = 0; x < matrix[y].length; x++) {
        if (matrix[y][x]) cb(x, y);
      }
    }
  }

  function drawPreview(ctx, canvas, type) {
    ctx.fillStyle = boardTheme().bg;
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    if (!type) return;
    const matrix = SHAPES[type];
    const size = 24;
    const n = matrix.length;
    const offsetX = (canvas.width - n * size) / 2;
    const offsetY = (canvas.height - n * size) / 2;
    ctx.save();
    ctx.translate(offsetX, offsetY);
    forEachCell(matrix, (x, y) => drawCell(ctx, x, y, COLORS[type], size));
    ctx.restore();
  }

  function drawNextQueue() {
    nextCtx.fillStyle = boardTheme().bg;
    nextCtx.fillRect(0, 0, nextCanvas.width, nextCanvas.height);
    const slotHeight = 120;
    for (let i = 0; i < 3; i++) {
      const type = queue[i];
      if (!type) continue;
      const matrix = SHAPES[type];
      const size = 22;
      const n = matrix.length;
      const offsetX = (nextCanvas.width - n * size) / 2;
      const offsetY = i * slotHeight + (slotHeight - n * size) / 2;
      nextCtx.save();
      nextCtx.translate(offsetX, offsetY);
      forEachCell(matrix, (x, y) => drawCell(nextCtx, x, y, COLORS[type], size));
      nextCtx.restore();
    }
  }

  function draw() {
    drawBoard();
    if (settings.showNext) drawNextQueue();
    if (settings.showHold) drawPreview(holdCtx, holdCanvas, hold);
  }

  // ---------- Main loop ----------
  function update(time = 0) {
    const delta = time - lastTime;
    lastTime = time;

    if (!gameOver && !paused) {
      if (clearPhase === 'flash') {
        clearTimer -= delta;
        if (clearTimer <= 0) {
          fallShiftMap = {};
          for (let i = 0; i < ROWS; i++) {
            if (!clearingRows.includes(i)) {
              fallShiftMap[i] = clearingRows.filter((r) => r > i).length;
            }
          }
          clearPhase = 'fall';
          clearTimer = FALL_DURATION;
        }
      } else if (clearPhase === 'fall') {
        clearTimer -= delta;
        if (clearTimer <= 0) {
          clearRows(clearingRows);
          clearingRows = [];
          clearPhase = null;
          fallShiftMap = null;
          spawnPiece();
        }
      } else {
        dropCounter += delta;
        if (dropCounter > dropInterval) {
          if (!collides(current.matrix, current.x, current.y + 1)) {
            current.y++;
          } else {
            lockPiece();
          }
          dropCounter = 0;
        }
      }
    }

    draw();
    animationId = requestAnimationFrame(update);
  }

  // ---------- Input ----------
  const keyState = {};
  document.addEventListener('keydown', (e) => {
    if (e.repeat && ['ArrowLeft', 'ArrowRight', 'ArrowDown'].indexOf(e.code) === -1) return;

    switch (e.code) {
      case 'ArrowLeft':
        move(-1);
        e.preventDefault();
        break;
      case 'ArrowRight':
        move(1);
        e.preventDefault();
        break;
      case 'ArrowDown':
        softDrop();
        e.preventDefault();
        break;
      case 'ArrowUp':
        rotate(1);
        e.preventDefault();
        break;
      case 'KeyZ':
        rotate(-1);
        break;
      case 'Space':
        hardDrop();
        e.preventDefault();
        break;
      case 'KeyC':
        holdPiece();
        break;
      case 'KeyP':
        togglePause();
        break;
      case 'Enter':
        if (gameOver) restart();
        break;
      default:
        break;
    }
  });

  // ---------- Start ----------
  applyTheme();
  applySettings();
  restart();
  animationId = requestAnimationFrame(update);
})();
