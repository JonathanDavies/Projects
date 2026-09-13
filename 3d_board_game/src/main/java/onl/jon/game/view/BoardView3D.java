package onl.jon.game.view;

import onl.jon.game.model.Space;
import onl.jon.game.model.SpaceType;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds and holds the 3D board geometry, and knows where each of the 40 spaces sits in world space. */
public class BoardView3D {

    // Corner tiles are visibly bigger than edge tiles, like a real board — but the two sizes must
    // be laid out with a non-uniform grid (corners wider, so their neighbors' spacing shrinks to
    // compensate). An earlier version placed oversized corners on a uniform grid without adjusting
    // neighbor spacing: corner half-width (47.25) + neighbor half-width (32.9) = 80.15, more than
    // the 70-unit center-to-center spacing, so corners overlapped their neighbors by ~10 units —
    // two opaque boxes sharing the same space at the same depth, which is genuine z-fighting no
    // amount of clip-plane tuning can fix. AXIS_POS below lays out 2 corners + 9 edges per side
    // (11 grid points) by actual size, so nothing overlaps.
    private static final double CORNER_SIZE = 78;
    private static final double EDGE_SIZE = 60;
    private static final double[] AXIS_POS = computeAxisPositions();
    private static final double BOARD_SIZE = AXIS_POS[10] + CORNER_SIZE / 2 - (AXIS_POS[0] - CORNER_SIZE / 2);
    private static final double TILE_TOP_Y = -3;
    private static final double MARKER_SIZE = 13;
    private static final double MARKER_HEIGHT = 18;

    private final Group root = new Group();
    private final Group tokensGroup = new Group();
    private final Map<Integer, Point3D> tileWorldPos = new HashMap<>();
    /** Where an ownership marker sits on each tile: pushed toward the tile's outer edge, on top
     *  of the tile surface, so it never collides with the color band or label (which sit toward
     *  the board's center). */
    private final Map<Integer, Point3D> markerAnchor = new HashMap<>();
    private final Map<Integer, Node> ownerMarkers = new HashMap<>();

    public BoardView3D(List<Space> spaces) {
        buildBoard(spaces);
    }

    public Group getRoot() {
        return root;
    }

    public Group getTokensGroup() {
        return tokensGroup;
    }

    public Point3D worldPositionFor(int index) {
        return tileWorldPos.get(index);
    }

    private void buildBoard(List<Space> spaces) {
        Box base = new Box(BOARD_SIZE + 24, 1, BOARD_SIZE + 24);
        // Deliberately a mid-brightness green, not a dark forest green: with a single overhead
        // light, tiles far from board-center catch that light at a glancing angle and their
        // Phong-computed diffuse contribution drops toward zero, leaving only the ambient term —
        // a very dark base color times even generous ambient still renders as near-black there.
        base.setMaterial(new PhongMaterial(Color.web("#1d8a45")));
        base.setTranslateY(0.5);
        root.getChildren().add(base);

        for (Space space : spaces) {
            int i = space.getPosition();
            int[] grid = gridCoordFor(i);
            double x = AXIS_POS[grid[0]];
            double z = AXIS_POS[grid[1]];
            boolean corner = i % 10 == 0;
            double size = corner ? CORNER_SIZE : EDGE_SIZE;

            // Tiles are kept thin (height 3) for the same reason as the base: at a steep-ish
            // orbit angle, 40 tiles' side walls are what's actually facing the camera, and a
            // taller box here means more dark wall area filling the screen.
            Box tile = new Box(size, 3, size);
            tile.setTranslateX(x);
            tile.setTranslateZ(z);
            tile.setTranslateY(-1.5);
            tile.setMaterial(new PhongMaterial(baseColorFor(space)));
            root.getChildren().add(tile);

            if (space.getColorGroup().isPropertyGroup()) {
                Box band = buildColorBand(space, x, z, size, grid);
                root.getChildren().add(band);
            }

            if (space.getType() == SpaceType.GO) {
                root.getChildren().add(buildCheckerboard(x, z, size));
            }

            Node label = buildLabel(space, x, z, size, grid);
            root.getChildren().add(label);

            tileWorldPos.put(i, new Point3D(x, -5, z));
            markerAnchor.put(i, outwardMarkerAnchor(x, z, size, grid));
        }

        root.getChildren().add(tokensGroup);
    }

    private Point3D outwardMarkerAnchor(double x, double z, double size, int[] grid) {
        double outward = size * 0.36;
        double mx = x;
        double mz = z;
        if (grid[1] == 10) {
            mz = z + outward; // bottom edge: push toward the board's outer rim
        } else if (grid[1] == 0) {
            mz = z - outward; // top edge
        } else if (grid[0] == 0) {
            mx = x - outward; // left edge
        } else if (grid[0] == 10) {
            mx = x + outward; // right edge
        }
        return new Point3D(mx, TILE_TOP_Y, mz);
    }

    /** Shows a small player-colored marker on the given tile (bought property/railroad/utility). */
    public void setOwnerMarker(int position, Color ownerColor) {
        removeOwnerMarker(position);
        Point3D anchor = markerAnchor.get(position);
        if (anchor == null) {
            return;
        }
        Box marker = new Box(MARKER_SIZE, MARKER_HEIGHT, MARKER_SIZE);
        marker.setMaterial(new PhongMaterial(ownerColor));
        marker.setTranslateX(anchor.getX());
        marker.setTranslateZ(anchor.getZ());
        marker.setTranslateY(anchor.getY() - MARKER_HEIGHT / 2);
        root.getChildren().add(marker);
        ownerMarkers.put(position, marker);
    }

    /** Removes the ownership marker from a tile (property returned to the bank on bankruptcy). */
    public void removeOwnerMarker(int position) {
        Node existing = ownerMarkers.remove(position);
        if (existing != null) {
            root.getChildren().remove(existing);
        }
    }

    /**
     * Center coordinate (along one axis, before centering the whole board on the origin) for each
     * of the 11 grid points along one edge: index 0 and 10 are corners (CORNER_SIZE wide), 1-9 are
     * edge tiles (EDGE_SIZE wide), laid edge-to-edge with no gap and no overlap.
     */
    private static double[] computeAxisPositions() {
        double[] sizes = new double[11];
        sizes[0] = CORNER_SIZE;
        for (int i = 1; i <= 9; i++) {
            sizes[i] = EDGE_SIZE;
        }
        sizes[10] = CORNER_SIZE;

        double[] pos = new double[11];
        double cursor = 0;
        for (int i = 0; i <= 10; i++) {
            pos[i] = cursor + sizes[i] / 2;
            cursor += sizes[i];
        }
        double half = cursor / 2;
        for (int i = 0; i <= 10; i++) {
            pos[i] -= half;
        }
        return pos;
    }

    /** Maps board index 0..39 onto an 11x11 grid perimeter (0,0)-(10,10), matching the classic square board shape. */
    private int[] gridCoordFor(int i) {
        if (i <= 10) {
            return new int[]{10 - i, 10};
        } else if (i <= 20) {
            return new int[]{0, 10 - (i - 10)};
        } else if (i <= 30) {
            return new int[]{i - 20, 0};
        } else {
            return new int[]{10, i - 30};
        }
    }

    private Box buildColorBand(Space space, double x, double z, double size, int[] grid) {
        boolean onBottomOrTop = grid[1] == 10 || grid[1] == 0;
        double bandThickness = size * 0.22;
        Box band;
        if (onBottomOrTop) {
            band = new Box(size * 0.9, 1.2, bandThickness);
        } else {
            band = new Box(bandThickness, 1.2, size * 0.9);
        }
        double offset = size * 0.36;
        double bx = x;
        double bz = z;
        if (grid[1] == 10) {
            bz = z - offset; // bottom row: band faces toward board center (north)
        } else if (grid[1] == 0) {
            bz = z + offset; // top row: band faces south
        } else if (grid[0] == 0) {
            bx = x + offset; // left column: band faces east
        } else if (grid[0] == 10) {
            bx = x - offset; // right column: band faces west
        }
        band.setTranslateX(bx);
        band.setTranslateZ(bz);
        band.setTranslateY(-3.2);
        band.setMaterial(new PhongMaterial(space.getColorGroup().getColor()));
        return band;
    }

    /**
     * A black-and-white checkerboard overlay for the GO tile, like a finish-line flag.
     * Chosen instead of any single solid color: the four player tokens (crimson, royalblue,
     * gold, mediumseagreen) span red/blue/yellow/green, so any one tile color inevitably matches
     * one of them closely (the original yellow nearly matched the gold token). A checkerboard
     * contains both a true black and a true white square, guaranteeing strong contrast against
     * any token color that lands on it, not just the one that prompted the fix.
     */
    private Group buildCheckerboard(double x, double z, double size) {
        Group group = new Group();
        int n = 4;
        double cell = size / n;
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                boolean black = (row + col) % 2 == 0;
                Box square = new Box(cell * 0.96, 0.8, cell * 0.96);
                square.setMaterial(new PhongMaterial(black ? Color.BLACK : Color.WHITE));
                square.setTranslateX(x - size / 2 + cell * (col + 0.5));
                square.setTranslateZ(z - size / 2 + cell * (row + 0.5));
                square.setTranslateY(TILE_TOP_Y - 0.4);
                group.getChildren().add(square);
            }
        }
        return group;
    }

    private static final double LABEL_MAX_FONT = 9;
    private static final double LABEL_MIN_FONT = 6;
    private static final double LABEL_WIDTH_MARGIN = 0.85;

    /**
     * Lays text flat on the tile, always reading left-to-right along world X, with the same fixed
     * orientation on every tile regardless of which edge it's on.
     * <p>
     * Earlier versions tried to make the far edge's text look "right side up" by rotating it -
     * either 90/270 degrees (which reads as text running vertically up the screen from a tilted
     * camera) or 180 degrees. The 180-degree version looked like a reasonable fix (a real board's
     * far-edge text is genuinely rotated 180 relative to the near edge) but verified by direct
     * render: a 180-degree rotation of flat text doesn't just turn it upside-down, it also
     * reverses reading order around the center - "BOARDWALK" rendered as mirrored, backwards
     * text, not just upside-down "BOARDWALK". There's no simple in-plane rotation that makes the
     * far edge simultaneously right-side-up AND normal reading order from one fixed viewpoint, so
     * every label just uses the same orientation. The tradeoff: far-edge text reads upside-down
     * (not backwards) when the camera is on the near side - an unavoidable property of flat text
     * with a single default orientation, and far less broken-looking than reversed characters.
     * <p>
     * Long names (e.g. "Northumberland Avenue") are fit to the tile in three stages, tried in
     * order, so nothing ever overflows onto a neighboring tile: try the full name on one line at
     * the normal font size; if too wide, split it across two lines at whichever word boundary
     * minimizes the widest line; if still too wide, shrink the font (re-trying both one and two
     * lines at each size) until it fits.
     */
    private Node buildLabel(Space space, double x, double z, double size, int[] grid) {
        double inwardOffset = size * 0.22;
        double offsetZ = 0;
        if (grid[1] == 10) {
            offsetZ = -inwardOffset; // bottom edge: nudge toward center, away from the color band
        } else if (grid[1] == 0) {
            offsetZ = inwardOffset;  // top edge: nudge toward center, away from the color band
        }

        double maxWidth = size * LABEL_WIDTH_MARGIN;
        String[] lines = {space.getName()};
        double fontSize = LABEL_MIN_FONT;
        for (double f = LABEL_MAX_FONT; f >= LABEL_MIN_FONT - 0.01; f -= 0.5) {
            String[] singleLine = {space.getName()};
            String[] twoLines = splitTwoLines(space.getName(), f);
            if (fitsWidth(singleLine, f, maxWidth)) {
                lines = singleLine;
                fontSize = f;
                break;
            }
            if (twoLines.length == 2 && fitsWidth(twoLines, f, maxWidth)) {
                lines = twoLines;
                fontSize = f;
                break;
            }
            // Keep the smallest attempt as a fallback in case nothing fits even at
            // LABEL_MIN_FONT (not expected for real Monopoly names at these tile sizes, but this
            // guarantees we still render something reasonable instead of looping forever).
            lines = twoLines.length == 2 ? twoLines : singleLine;
            fontSize = f;
        }

        Group group = new Group();
        double lineHeight = fontSize * 1.15;
        double blockHalfHeight = (lines.length - 1) * lineHeight / 2.0;
        for (int i = 0; i < lines.length; i++) {
            Text lineText = new Text(lines[i]);
            lineText.setFont(Font.font(fontSize));
            lineText.setFill(Color.BLACK);
            lineText.getTransforms().add(new Rotate(-90, Rotate.X_AXIS));
            double width = lineText.getLayoutBounds().getWidth();
            lineText.setTranslateX(x - width / 2);
            lineText.setTranslateY(-4);
            // First line at +blockHalfHeight (less negative Z), each next line more negative -
            // matches how normal top-to-bottom multi-line text reads under this fixed
            // (-90 X, no yaw) orientation; verified visually.
            lineText.setTranslateZ(z + offsetZ + blockHalfHeight - i * lineHeight);
            group.getChildren().add(lineText);
        }
        return group;
    }

    private boolean fitsWidth(String[] lines, double fontSize, double maxWidth) {
        for (String line : lines) {
            if (measureWidth(line, fontSize) > maxWidth) {
                return false;
            }
        }
        return true;
    }

    private double measureWidth(String text, double fontSize) {
        Text probe = new Text(text);
        probe.setFont(Font.font(fontSize));
        return probe.getLayoutBounds().getWidth();
    }

    /** Splits `text` into two lines at whichever word boundary minimizes the wider of the two
     *  resulting lines. Returns a single-element array if there's only one word to split. */
    private String[] splitTwoLines(String text, double fontSize) {
        String[] words = text.split(" ");
        if (words.length < 2) {
            return new String[]{text};
        }
        String bestLine1 = null;
        String bestLine2 = null;
        double bestMax = Double.MAX_VALUE;
        for (int splitAt = 1; splitAt < words.length; splitAt++) {
            String line1 = String.join(" ", Arrays.asList(words).subList(0, splitAt));
            String line2 = String.join(" ", Arrays.asList(words).subList(splitAt, words.length));
            double widest = Math.max(measureWidth(line1, fontSize), measureWidth(line2, fontSize));
            if (widest < bestMax) {
                bestMax = widest;
                bestLine1 = line1;
                bestLine2 = line2;
            }
        }
        return new String[]{bestLine1, bestLine2};
    }

    private Color baseColorFor(Space space) {
        switch (space.getType()) {
            case GO:
                // Not a saturated color: the four player tokens (crimson, royalblue, gold,
                // mediumseagreen) already span red/blue/yellow/green, so any single saturated
                // tile color clashes with whichever token is closest to it in hue (originally
                // yellow #f7e017 nearly matched the gold token). A light neutral contrasts
                // against all four simultaneously instead of trading one clash for another.
                return Color.WHITE;
            case JAIL:
                return Color.web("#f5a623");
            case FREE_PARKING:
                return Color.web("#7fd1e0");
            case GO_TO_JAIL:
                return Color.web("#e05555");
            case CHANCE:
                return Color.web("#ffb6e1");
            case COMMUNITY_CHEST:
                return Color.web("#87cefa");
            case TAX:
                return Color.web("#c9c9c9");
            case RAILROAD:
                return Color.web("#eeeeee");
            case UTILITY:
                return Color.web("#eeeeee");
            case PROPERTY:
            default:
                return Color.web("#f2ead8");
        }
    }
}
