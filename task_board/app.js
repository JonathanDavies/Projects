(() => {
  "use strict";

  const STORAGE_KEY = "planner.board.v1";
  const FORMAT_VERSION = 1;

  // ---------- State ----------

  const uid = () =>
    (crypto.randomUUID ? crypto.randomUUID() : Date.now().toString(36) + Math.random().toString(36).slice(2));

  const defaultBoard = () => ({
    version: FORMAT_VERSION,
    title: "My Board",
    columns: [
      { id: uid(), title: "To Do", cards: [] },
      { id: uid(), title: "In Progress", cards: [] },
      { id: uid(), title: "Done", cards: [] },
    ],
  });

  let board = load();

  function load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) return normalise(JSON.parse(raw));
    } catch (e) {
      console.warn("Could not load saved board, starting fresh.", e);
    }
    return defaultBoard();
  }

  function save() {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(board));
  }

  function commit() {
    save();
    render();
  }

  /**
   * Validates and cleans a board object (from storage or an imported file).
   * Throws on anything that isn't recognisably a board.
   */
  function normalise(data) {
    if (!data || typeof data !== "object" || !Array.isArray(data.columns)) {
      throw new Error("Not a board file: missing a 'columns' array.");
    }
    const seen = new Set();
    const freshId = (id) => {
      const ok = typeof id === "string" && id && !seen.has(id);
      const result = ok ? id : uid();
      seen.add(result);
      return result;
    };
    return {
      version: FORMAT_VERSION,
      title: typeof data.title === "string" && data.title.trim() ? data.title : "My Board",
      columns: data.columns.map((col, i) => {
        if (!col || typeof col !== "object") throw new Error(`Column ${i + 1} is not an object.`);
        return {
          id: freshId(col.id),
          title: String(col.title ?? `Column ${i + 1}`),
          pinned: Boolean(col.pinned),
          cards: (Array.isArray(col.cards) ? col.cards : []).map((card, j) => {
            if (!card || typeof card !== "object") {
              throw new Error(`Card ${j + 1} in column "${col.title}" is not an object.`);
            }
            return {
              id: freshId(card.id),
              title: String(card.title ?? "Untitled"),
              description: String(card.description ?? ""),
              createdAt: card.createdAt || new Date().toISOString(),
            };
          }),
        };
      }),
    };
  }

  const findColumn = (colId) => board.columns.find((c) => c.id === colId);

  function findCard(cardId) {
    for (const col of board.columns) {
      const idx = col.cards.findIndex((c) => c.id === cardId);
      if (idx !== -1) return { col, idx, card: col.cards[idx] };
    }
    return null;
  }

  // ---------- Actions ----------

  function addColumn() {
    const col = { id: uid(), title: "New column", pinned: false, cards: [] };
    board.columns.push(col);
    commit();
    const input = document.querySelector(`.column[data-id="${col.id}"] .column-title`);
    input?.focus();
    input?.select();
    scrollEl.scrollLeft = 1e9;
  }

  function removeColumn(colId) {
    const col = findColumn(colId);
    if (!col) return;
    if (col.cards.length && !confirm(`Delete "${col.title}" and its ${col.cards.length} card(s)?`)) return;
    board.columns = board.columns.filter((c) => c.id !== colId);
    commit();
  }

  function renameColumn(colId, title) {
    const col = findColumn(colId);
    if (!col) return;
    col.title = title.trim() || col.title;
    save();
  }

  function togglePin(colId) {
    const col = findColumn(colId);
    if (!col) return;
    col.pinned = !col.pinned;
    commit();
  }

  /** Moves a column to position `toIndex` among the pinned (or unpinned) columns. */
  function moveColumn(colId, pinned, toIndex) {
    const from = board.columns.findIndex((c) => c.id === colId);
    if (from === -1) return;
    const [col] = board.columns.splice(from, 1);
    col.pinned = pinned;
    const group = board.columns.filter((c) => c.pinned === pinned);
    let at;
    if (toIndex < group.length) at = board.columns.indexOf(group[toIndex]);
    else if (group.length) at = board.columns.indexOf(group[group.length - 1]) + 1;
    else at = pinned ? 0 : board.columns.length;
    board.columns.splice(at, 0, col);
    commit();
  }

  function addCard(colId, title) {
    const col = findColumn(colId);
    if (!col || !title.trim()) return;
    col.cards.push({ id: uid(), title: title.trim(), description: "", createdAt: new Date().toISOString() });
    commit();
  }

  function moveCard(cardId, toColId, toIndex) {
    const found = findCard(cardId);
    const target = findColumn(toColId);
    if (!found || !target) return;
    found.col.cards.splice(found.idx, 1);
    if (found.col === target && found.idx < toIndex) toIndex--;
    target.cards.splice(toIndex, 0, found.card);
    commit();
  }

  function removeCard(cardId) {
    const found = findCard(cardId);
    if (!found) return;
    found.col.cards.splice(found.idx, 1);
    commit();
  }

  // ---------- Rendering ----------

  const boardEl = document.getElementById("board");
  const pinnedEl = document.getElementById("pinned");
  const scrollEl = document.getElementById("scrolling");
  const titleEl = document.getElementById("board-title");

  function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(props)) {
      if (k === "dataset") Object.assign(node.dataset, v);
      else if (k.startsWith("on")) node.addEventListener(k.slice(2), v);
      else if (k in node) node[k] = v;
      else node.setAttribute(k, v);
    }
    node.append(...children.filter(Boolean));
    return node;
  }

  function render() {
    if (document.activeElement !== titleEl) titleEl.value = board.title;
    document.title = `${board.title} · Planner`;
    pinnedEl.replaceChildren();
    scrollEl.replaceChildren();

    if (!board.columns.length) {
      scrollEl.append(el("p", { className: "empty" }, "No columns yet. Use “+ Add column” to get started."));
    }
    for (const col of board.columns) (col.pinned ? pinnedEl : scrollEl).append(renderColumn(col));
    pinnedEl.classList.toggle("is-empty", !board.columns.some((c) => c.pinned));
  }

  function renderColumn(col) {
    const titleInput = el("input", {
      className: "column-title",
      value: col.title,
      maxLength: 60,
      "aria-label": "Column title",
      onchange: (e) => renameColumn(col.id, e.target.value),
      onkeydown: (e) => { if (e.key === "Enter") e.target.blur(); },
      // Stop the header's drag from hijacking text selection
      onmousedown: (e) => e.stopPropagation(),
    });

    const header = el(
      "div",
      { className: "column-header", draggable: true },
      el("span", { className: "grip", title: "Drag to reorder column", "aria-hidden": "true" }, "⠿"),
      titleInput,
      el("span", { className: "count" }, String(col.cards.length)),
      el("button", {
        className: `icon pin${col.pinned ? " active" : ""}`,
        type: "button",
        title: col.pinned ? "Unpin column" : "Pin column to the left",
        "aria-label": `${col.pinned ? "Unpin" : "Pin"} column ${col.title}`,
        "aria-pressed": String(col.pinned),
        textContent: "📌",
        onclick: () => togglePin(col.id),
      }),
      el("button", {
        className: "icon",
        type: "button",
        title: "Delete column",
        "aria-label": `Delete column ${col.title}`,
        textContent: "✕",
        onclick: () => removeColumn(col.id),
      })
    );

    const list = el("div", { className: "card-list", dataset: { colId: col.id } });
    col.cards.forEach((card) => list.append(renderCard(card)));

    const column = el("section", { className: "column", dataset: { id: col.id } }, header, list, renderAddCard(col));

    header.addEventListener("dragstart", (e) => {
      if (e.target !== header) return;
      drag = { type: "column", id: col.id };
      e.dataTransfer.effectAllowed = "move";
      e.dataTransfer.setData("text/plain", col.title);
      requestAnimationFrame(() => {
        column.classList.add("dragging");
        boardEl.classList.add("dragging-column");
      });
    });
    header.addEventListener("dragend", endDrag);

    return column;
  }

  function renderCard(card) {
    const node = el(
      "article",
      { className: "card", draggable: true, tabIndex: 0, dataset: { id: card.id } },
      el("div", { className: "card-title" }, card.title),
      card.description && el("div", { className: "card-desc-hint" }, "≡ has description")
    );
    node.addEventListener("click", () => openCardDialog(card.id));
    node.addEventListener("keydown", (e) => { if (e.key === "Enter") openCardDialog(card.id); });
    node.addEventListener("dragstart", (e) => {
      e.stopPropagation();
      drag = { type: "card", id: card.id };
      e.dataTransfer.effectAllowed = "move";
      e.dataTransfer.setData("text/plain", card.title);
      requestAnimationFrame(() => node.classList.add("dragging"));
    });
    node.addEventListener("dragend", endDrag);
    return node;
  }

  function renderAddCard(col) {
    const wrap = el("div", { className: "add-card" });
    const showButton = () =>
      wrap.replaceChildren(el("button", { type: "button", textContent: "+ Add a card", onclick: showForm }));

    function showForm() {
      const input = el("textarea", { rows: 2, placeholder: "Enter a title for this card…" });
      const submit = () => {
        const value = input.value;
        if (!value.trim()) return;
        addCard(col.id, value);
        // Re-render replaced this column; reopen the form for quick multi-add
        document.querySelector(`.column[data-id="${col.id}"] .add-card button`)?.click();
      };
      input.addEventListener("keydown", (e) => {
        if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); submit(); }
        if (e.key === "Escape") showButton();
      });
      wrap.replaceChildren(
        input,
        el(
          "div",
          { className: "add-card-row" },
          el("button", { type: "button", className: "primary", textContent: "Add card", onclick: submit }),
          el("button", { type: "button", className: "icon", textContent: "✕", "aria-label": "Cancel", onclick: showButton })
        )
      );
      input.focus();
    }

    showButton();
    return wrap;
  }

  // ---------- Drag and drop ----------

  let drag = null; // { type: "card" | "column", id }
  const placeholder = el("div", { className: "placeholder" });

  function endDrag() {
    drag = null;
    placeholder.remove();
    boardEl.classList.remove("dragging-column");
    document.querySelectorAll(".dragging, .drop-target").forEach((n) => n.classList.remove("dragging", "drop-target"));
  }

  // Index of the first child (of the given selector) whose midpoint is past the pointer.
  function insertionIndex(container, selector, pos, axis) {
    const items = [...container.querySelectorAll(`:scope > ${selector}:not(.dragging)`)];
    const next = items.find((item) => {
      const r = item.getBoundingClientRect();
      return axis === "y" ? pos < r.top + r.height / 2 : pos < r.left + r.width / 2;
    });
    return { before: next || null };
  }

  boardEl.addEventListener("dragover", (e) => {
    if (!drag) return;

    if (drag.type === "card") {
      const list = e.target.closest(".column")?.querySelector(".card-list");
      if (!list) return;
      e.preventDefault();
      document.querySelectorAll(".drop-target").forEach((n) => n !== list && n.classList.remove("drop-target"));
      list.classList.add("drop-target");
      placeholder.removeAttribute("style");
      const { before } = insertionIndex(list, ".card", e.clientY, "y");
      if (before) list.insertBefore(placeholder, before);
      else list.append(placeholder);
    } else {
      e.preventDefault();
      const lane = e.target.closest(".lane") || scrollEl;
      const { before } = insertionIndex(lane, ".column", e.clientX, "x");
      placeholder.style.width = "280px";
      placeholder.style.height = "80px";
      placeholder.style.flex = "0 0 280px";
      if (before) lane.insertBefore(placeholder, before);
      else lane.append(placeholder);
    }
  });

  boardEl.addEventListener("drop", (e) => {
    if (!drag || !placeholder.parentElement) return;
    e.preventDefault();
    const current = drag;

    if (current.type === "card") {
      const list = placeholder.parentElement;
      // Counts the dragged card too if it sits above the drop point; moveCard compensates.
      const index = countBefore(list, ".card");
      endDrag();
      moveCard(current.id, list.dataset.colId, index);
    } else {
      const lane = placeholder.parentElement;
      const index = countBefore(lane, ".column:not(.dragging)");
      endDrag();
      moveColumn(current.id, lane === pinnedEl, index);
    }
  });

  function countBefore(container, selector) {
    const children = [...container.children];
    return children.slice(0, children.indexOf(placeholder)).filter((n) => n.matches(selector)).length;
  }

  // ---------- Card dialog ----------

  const dialog = document.getElementById("card-dialog");
  const dialogTitle = document.getElementById("card-title");
  const dialogDesc = document.getElementById("card-desc");
  let editingCardId = null;

  function openCardDialog(cardId) {
    const found = findCard(cardId);
    if (!found) return;
    editingCardId = cardId;
    dialogTitle.value = found.card.title;
    dialogDesc.value = found.card.description;
    dialog.showModal();
    dialogTitle.focus();
  }

  dialog.addEventListener("close", () => {
    const found = editingCardId && findCard(editingCardId);
    editingCardId = null;
    if (!found) return;
    if (dialog.returnValue === "save" && dialogTitle.value.trim()) {
      found.card.title = dialogTitle.value.trim();
      found.card.description = dialogDesc.value;
      commit();
    } else if (dialog.returnValue === "delete") {
      if (confirm(`Delete card "${found.card.title}"?`)) removeCard(found.card.id);
    }
  });

  // ---------- Import / export ----------

  function exportBoard() {
    const data = { ...board, exportedAt: new Date().toISOString() };
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const slug = board.title.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "") || "board";
    const a = el("a", { href: url, download: `${slug}-${new Date().toISOString().slice(0, 10)}.json` });
    document.body.append(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast("Board exported");
  }

  const fileInput = document.getElementById("import-file");

  fileInput.addEventListener("change", async () => {
    const file = fileInput.files[0];
    fileInput.value = "";
    if (!file) return;
    try {
      const imported = normalise(JSON.parse(await file.text()));
      const cardCount = imported.columns.reduce((n, c) => n + c.cards.length, 0);
      const msg =
        `Replace the current board with "${imported.title}" ` +
        `(${imported.columns.length} columns, ${cardCount} cards)?\n\n` +
        `Your current board will be overwritten. Export it first if you want to keep it.`;
      if (!confirm(msg)) return;
      board = imported;
      commit();
      toast("Board imported");
    } catch (err) {
      alert(`Import failed: ${err.message}`);
    }
  });

  // ---------- Misc ----------

  let toastTimer;
  function toast(message) {
    const t = document.getElementById("toast");
    t.textContent = message;
    t.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove("show"), 2000);
  }

  titleEl.addEventListener("change", () => {
    board.title = titleEl.value.trim() || "My Board";
    commit();
  });
  titleEl.addEventListener("keydown", (e) => { if (e.key === "Enter") titleEl.blur(); });

  document.getElementById("add-column").addEventListener("click", addColumn);
  document.getElementById("export").addEventListener("click", exportBoard);
  document.getElementById("import").addEventListener("click", () => fileInput.click());
  document.getElementById("reset").addEventListener("click", () => {
    if (!confirm("Start a new board? The current board and all its cards will be deleted.")) return;
    board = defaultBoard();
    commit();
  });

  // Keep multiple tabs in sync
  window.addEventListener("storage", (e) => {
    if (e.key !== STORAGE_KEY) return;
    board = load();
    render();
  });

  render();
})();
