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
- Cards: add with "+ Add a card" (Enter adds, Shift+Enter for a new line, Esc to close), click a card to edit its title, description or tag, duplicate it (this saves any edits and puts the copy directly below), or delete it, drag cards to reorder or move between columns.
- Tags: a card can have one optional colour tag (red, orange, yellow, green, teal, blue, purple or pink), chosen when editing the card and shown as the card's border.
- Filter: click a colour in the top bar to show only cards with that tag; click it again or "Show all" to clear. Column counts show matching/total. Cards added while filtering get that tag. The filter isn't saved, and export always includes every card.
- Hide empty columns: tick the box in the top bar to hide columns with no cards (or, while filtering, no matching cards). It isn't saved, and turns off when you add a column.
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
        { "id": "…", "title": "Write spec", "description": "", "tag": "blue", "createdAt": "2026-12-20T10:00:00.000Z" }
      ]
    }
  ]
}
```
