package onl.jon.game.view;

import onl.jon.game.engine.GameEngine;
import onl.jon.game.engine.RollResult;
import onl.jon.game.model.Player;
import onl.jon.game.model.Space;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.scene.SubScene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Sphere;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Wires the GameEngine to the JavaFX UI: player panel, dice/log, turn buttons, and token motion. */
public class GameController {

    private static final double HOP_MS = 160;
    private static final double WARP_MS = 450;
    private static final double HOP_HEIGHT = 22;

    private final GameEngine engine;
    private final BoardView3D boardView;

    private final Label diceLabel = new Label("Roll the dice to begin!");
    private final TextArea logArea = new TextArea();
    private final VBox playerPanel = new VBox(8);
    private final Button rollButton = new Button("Roll Dice");
    private final Button buyButton = new Button("Buy Property");
    private final Button endTurnButton = new Button("End Turn");
    private final Button resetViewButton = new Button("Reset View");
    private final CameraRig cameraRig;
    private final DiceView diceView = new DiceView();

    /** One persistent token node per player, animated in place rather than rebuilt each refresh. */
    private final Map<Player, Sphere> tokenNodes = new LinkedHashMap<>();

    private boolean hasRolledThisTurn = false;
    /** Non-null while that player's token is mid-animation; refresh() leaves their token alone. */
    private Player animatingPlayer = null;

    public GameController(GameEngine engine, BoardView3D boardView, CameraRig cameraRig) {
        this.engine = engine;
        this.boardView = boardView;
        this.cameraRig = cameraRig;
    }

    public BorderPane buildUI(SubScene subScene) {
        BorderPane root = new BorderPane();

        StackPane center = new StackPane(subScene);
        subScene.widthProperty().bind(center.widthProperty());
        subScene.heightProperty().bind(center.heightProperty());
        root.setCenter(center);

        VBox side = new VBox(14);
        side.setPadding(new Insets(16));
        side.setPrefWidth(300);
        side.setStyle("-fx-background-color: #222831;");

        Label title = new Label("3D Monopoly");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: bold;");

        playerPanel.setStyle("-fx-background-color: #393e46; -fx-padding: 10; -fx-background-radius: 6;");

        diceLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");

        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setPrefHeight(260);

        rollButton.setOnAction(e -> onRoll());
        buyButton.setOnAction(e -> onBuy());
        endTurnButton.setOnAction(e -> onEndTurn());
        resetViewButton.setOnAction(e -> cameraRig.resetView());
        HBox buttons = new HBox(8, rollButton, buyButton, endTurnButton);
        buttons.setAlignment(Pos.CENTER);

        GridPane panPad = buildPanPad();
        HBox resetRow = new HBox(resetViewButton);
        resetRow.setAlignment(Pos.CENTER);

        Label hint = new Label("Drag to orbit, scroll to zoom. Use the pad (or shift+drag) to move around the board.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 11px;");

        side.getChildren().addAll(title, playerPanel, diceLabel, buttons, panPad, resetRow, hint, logArea);
        root.setRight(side);

        initTokens();
        boardView.getRoot().getChildren().add(diceView.getNode());
        refresh();
        return root;
    }

    /** A 3x3 arrow pad that pans the camera in fixed steps — a reliable fallback for anyone whose
     *  mouse/trackpad doesn't cleanly send a secondary-button or shift-modified drag. */
    private GridPane buildPanPad() {
        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(4);
        grid.setAlignment(Pos.CENTER);

        double step = 60;
        addPanButton(grid, "↖", -step, -step, 0, 0); // NW
        addPanButton(grid, "↑", 0, -step, 1, 0);      // N
        addPanButton(grid, "↗", step, -step, 2, 0);   // NE
        addPanButton(grid, "←", -step, 0, 0, 1);      // W
        addPanButton(grid, "→", step, 0, 2, 1);       // E
        addPanButton(grid, "↙", -step, step, 0, 2);   // SW
        addPanButton(grid, "↓", 0, step, 1, 2);       // S
        addPanButton(grid, "↘", step, step, 2, 2);    // SE
        return grid;
    }

    private void addPanButton(GridPane grid, String arrow, double dx, double dy, int col, int row) {
        Button b = new Button(arrow);
        b.setPrefWidth(32);
        b.setOnAction(e -> cameraRig.panBy(dx, dy));
        grid.add(b, col, row);
    }

    private void onRoll() {
        if (hasRolledThisTurn || engine.isGameOver() || animatingPlayer != null) {
            return;
        }
        Player mover = engine.getCurrentPlayer();
        int boardSize = engine.getBoard().size();
        int oldPos = mover.getPosition();

        // The engine resolves the whole turn (movement, rent, cards, bankruptcy) synchronously
        // and immediately, so by the time this returns, mover.getPosition() is already the final
        // position and the log already has every resulting message. We hold that log, the dice
        // label, and the player-panel refresh back until the dice have tumbled to a stop and the
        // token has visually finished walking, so nothing is revealed before the pieces get there.
        RollResult result = engine.rollAndMove();
        hasRolledThisTurn = true;

        animatingPlayer = mover;
        updateButtonStates();

        diceView.roll(result.die1, result.die2, () -> {
            diceLabel.setText(mover.getName() + " rolled " + result.die1 + " + " + result.die2
                    + " = " + result.sum());

            int finalPos = mover.getPosition();
            if (finalPos == oldPos) {
                // No movement happened at all (e.g. stuck in jail on a non-double) - nothing to walk.
                animatingPlayer = null;
                appendLog();
                refresh();
                checkGameOver();
                return;
            }

            List<Integer> primaryPath = buildPath(oldPos, result.sum(), boardSize);
            int primaryEnd = primaryPath.get(primaryPath.size() - 1);

            animateAlongPath(mover, oldPos, primaryPath, HOP_MS, () -> {
                Runnable finish = () -> {
                    animatingPlayer = null;
                    appendLog();
                    refresh();
                    checkGameOver();
                };
                if (primaryEnd != finalPos) {
                    // A Chance/Community Chest card (or Go To Jail) moved the player again after
                    // the dice-driven walk. We don't know the "reason" geometrically, so this
                    // plays as one longer warp hop straight to the final tile.
                    animateAlongPath(mover, primaryEnd, List.of(finalPos), WARP_MS, finish);
                } else {
                    finish.run();
                }
            });
        });
    }

    /** The sequence of tile indices stepped through when moving `steps` spaces forward from `start`. */
    private List<Integer> buildPath(int start, int steps, int boardSize) {
        List<Integer> path = new ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            path.add((start + i) % boardSize);
        }
        return path;
    }

    private void animateAlongPath(Player mover, int startPos, List<Integer> path, double hopMs, Runnable onComplete) {
        Sphere token = tokenNodes.get(mover);
        SequentialTransition sequence = new SequentialTransition();
        int previous = startPos;
        for (int pos : path) {
            Point3D from = boardView.worldPositionFor(previous);
            Point3D to = boardView.worldPositionFor(pos);
            sequence.getChildren().add(buildHop(token, from, to, hopMs));
            previous = pos;
        }
        sequence.setOnFinished(e -> onComplete.run());
        sequence.play();
    }

    /** One hop: an arc from `from` to `to` that rises in the middle, purely for a "hopping piece"
     *  feel rather than the token sliding flat across the board. */
    private Timeline buildHop(Sphere token, Point3D from, Point3D to, double durationMs) {
        double liftY = Math.min(from.getY(), to.getY()) - HOP_HEIGHT;
        double midX = (from.getX() + to.getX()) / 2;
        double midZ = (from.getZ() + to.getZ()) / 2;

        KeyFrame start = new KeyFrame(Duration.ZERO,
                new KeyValue(token.translateXProperty(), from.getX()),
                new KeyValue(token.translateYProperty(), from.getY()),
                new KeyValue(token.translateZProperty(), from.getZ()));
        KeyFrame mid = new KeyFrame(Duration.millis(durationMs * 0.5),
                new KeyValue(token.translateXProperty(), midX, Interpolator.EASE_OUT),
                new KeyValue(token.translateYProperty(), liftY, Interpolator.EASE_OUT),
                new KeyValue(token.translateZProperty(), midZ, Interpolator.EASE_OUT));
        KeyFrame end = new KeyFrame(Duration.millis(durationMs),
                new KeyValue(token.translateXProperty(), to.getX(), Interpolator.EASE_IN),
                new KeyValue(token.translateYProperty(), to.getY(), Interpolator.EASE_IN),
                new KeyValue(token.translateZProperty(), to.getZ(), Interpolator.EASE_IN));

        Timeline timeline = new Timeline(start, mid, end);
        return timeline;
    }

    private void onBuy() {
        if (animatingPlayer != null) {
            return;
        }
        engine.buyCurrentProperty();
        appendLog();
        refresh();
    }

    private void onEndTurn() {
        if (animatingPlayer != null || (!hasRolledThisTurn && !engine.isGameOver())) {
            return;
        }
        engine.endTurn();
        hasRolledThisTurn = false;
        diceLabel.setText(engine.getCurrentPlayer().getName() + "'s turn. Roll the dice!");
        appendLog();
        refresh();
        checkGameOver();
    }

    private void checkGameOver() {
        if (engine.isGameOver()) {
            Player winner = engine.getWinner();
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Game Over");
            alert.setHeaderText(winner != null ? winner.getName() + " wins!" : "Game Over");
            alert.setContentText("All other players went bankrupt.");
            alert.showAndWait();
            rollButton.setDisable(true);
            buyButton.setDisable(true);
            endTurnButton.setDisable(true);
        }
    }

    private void appendLog() {
        for (String line : engine.drainLog()) {
            logArea.appendText(line + "\n");
        }
    }

    private void refresh() {
        updatePlayerPanel();
        updateTokens();
        updateOwnershipMarkers();
        updateButtonStates();
    }

    /** Keeps each ownable tile's marker in sync with its current owner (added on purchase,
     *  removed again if the owner goes bankrupt and the property returns to the bank). */
    private void updateOwnershipMarkers() {
        for (Space space : engine.getBoard()) {
            if (!space.isOwnable()) {
                continue;
            }
            Player owner = space.getOwner();
            if (owner == null) {
                boardView.removeOwnerMarker(space.getPosition());
            } else {
                boardView.setOwnerMarker(space.getPosition(), owner.getTokenColor());
            }
        }
    }

    private void updateButtonStates() {
        boolean over = engine.isGameOver();
        boolean busy = animatingPlayer != null;
        rollButton.setDisable(hasRolledThisTurn || over || busy);
        buyButton.setDisable(over || busy || !engine.canBuyCurrentSpace());
        endTurnButton.setDisable(over || busy || !hasRolledThisTurn);
    }

    private void updatePlayerPanel() {
        playerPanel.getChildren().clear();
        Player current = engine.getCurrentPlayer();
        for (Player p : engine.getPlayers()) {
            String prefix = (p == current && !engine.isGameOver()) ? "-> " : "   ";
            String status = p.isBankrupt() ? " (bankrupt)" : "";
            Label l = new Label(prefix + p.getName() + status + " - $" + p.getMoney()
                    + " - " + p.getProperties().size() + " properties");
            l.setStyle("-fx-text-fill: " + toWeb(p.getTokenColor()) + "; -fx-font-weight: "
                    + (p == current ? "bold" : "normal") + ";");
            playerPanel.getChildren().add(l);
        }
    }

    private void initTokens() {
        for (Player p : engine.getPlayers()) {
            Sphere token = new Sphere(9);
            token.setMaterial(new PhongMaterial(p.getTokenColor()));
            boardView.getTokensGroup().getChildren().add(token);
            tokenNodes.put(p, token);
        }
    }

    /** Snaps every token except the one currently mid-animation to its resting position, grouping
     *  players sharing a tile into a small circle so they don't fully overlap. */
    private void updateTokens() {
        Map<Integer, List<Player>> byTile = new LinkedHashMap<>();
        for (Player p : engine.getPlayers()) {
            if (p.isBankrupt() || p == animatingPlayer) {
                continue;
            }
            byTile.computeIfAbsent(p.getPosition(), k -> new ArrayList<>()).add(p);
        }

        for (Player p : engine.getPlayers()) {
            Sphere token = tokenNodes.get(p);
            if (p.isBankrupt()) {
                token.setVisible(false);
                continue;
            }
            token.setVisible(true);
            if (p == animatingPlayer) {
                continue;
            }
            List<Player> group = byTile.get(p.getPosition());
            int count = group.size();
            int idx = group.indexOf(p);
            Point3D base = boardView.worldPositionFor(p.getPosition());
            double angle = count <= 1 ? 0 : (2 * Math.PI / count) * idx;
            double offsetX = count <= 1 ? 0 : Math.cos(angle) * 14;
            double offsetZ = count <= 1 ? 0 : Math.sin(angle) * 14;
            token.setTranslateX(base.getX() + offsetX);
            token.setTranslateY(base.getY());
            token.setTranslateZ(base.getZ() + offsetZ);
        }
    }

    private String toWeb(Color c) {
        return String.format("#%02x%02x%02x",
                (int) (c.getRed() * 255), (int) (c.getGreen() * 255), (int) (c.getBlue() * 255));
    }
}
