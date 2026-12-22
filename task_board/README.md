# Planner

A simple single-board task board (Trello-style). Plain HTML/CSS/JS, no build step, no dependencies.

## Run

Open `index.html` in a browser, or serve the folder:

```bash
python3 -m http.server 8765 --bind 127.0.0.1
```

then go to http://127.0.0.1:8765.

## Features

- Any number of columns: add, rename (click the title), delete, and reorder by dragging the ⠿ grip.
- Pin columns with 📌: pinned columns stay fixed on the left while the rest scroll horizontally. You can also pin or unpin a column by dragging it into or out of the pinned area. When nothing is pinned, a "Drop here to pin" zone appears while you drag a column.
- Cards: add with "+ Add a card" (Enter adds, Shift+Enter for a new line, Esc to close), click a card to edit its title/description or delete it, drag cards to reorder or move between columns.
- The board saves to `localStorage` automatically (key `planner.board.v1`) and stays in sync across open tabs.
- **Export JSON** downloads the whole board. **Import JSON** replaces the current board with a file, after a confirmation. Files are validated, and missing or duplicate ids are regenerated.
- **New board** clears everything back to To Do / In Progress / Done.

## JSON format

```json
{
  "version": 1,
  "title": "My Board",
  "columns": [
    {
      "id": "…",
      "title": "To Do",
      "pinned": false,
      "cards": [
        { "id": "…", "title": "Write spec", "description": "", "createdAt": "2026-12-20T10:00:00.000Z" }
      ]
    }
  ]
}
```
