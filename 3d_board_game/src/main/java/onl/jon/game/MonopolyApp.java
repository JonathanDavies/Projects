package onl.jon.game;

import onl.jon.game.engine.GameEngine;
import onl.jon.game.model.Board;
import onl.jon.game.model.Player;
import onl.jon.game.model.Space;
import onl.jon.game.view.BoardView3D;
import onl.jon.game.view.CameraRig;
import onl.jon.game.view.GameController;
import javafx.application.Application;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

public class MonopolyApp extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        List<Space> boardSpaces = Board.createStandardBoard();
        List<Player> players = createDefaultPlayers();
        GameEngine engine = new GameEngine(boardSpaces, players);
        BoardView3D boardView = new BoardView3D(boardSpaces);

        CameraRig cameraRig = new CameraRig();

        // Ambient-only, deliberately: verified by direct A/B render comparison that adding a
        // PointLight above the board — even at low intensity — makes small geometry (the
        // ownership markers) render partially black from some angles, while ambient alone renders
        // the exact same scene correctly from every angle tested. Ambient has no angle dependence,
        // so it can't reproduce that failure; a point light apparently can turn destructive when
        // combined with ambient on this geometry, which is a JavaFX 3D lighting quirk, not
        // something to keep tuning around. Simplest reliable fix: one light source, not two.
        AmbientLight ambient = new AmbientLight(Color.rgb(235, 235, 235));

        Group sceneRoot = new Group(boardView.getRoot(), cameraRig.getNode(), ambient);

        SubScene subScene = new SubScene(sceneRoot, 900, 700, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web("#87ceeb"));
        subScene.setCamera(cameraRig.getCamera());
        cameraRig.attachControls(subScene);

        GameController controller = new GameController(engine, boardView, cameraRig);
        BorderPane uiRoot = controller.buildUI(subScene);

        Scene scene = new Scene(uiRoot, 1250, 780);
        stage.setScene(scene);
        stage.setTitle("3D Monopoly");
        stage.show();
    }

    private List<Player> createDefaultPlayers() {
        List<Player> players = new ArrayList<>();
        players.add(new Player("Player 1", Color.CRIMSON, 1500));
        players.add(new Player("Player 2", Color.ROYALBLUE, 1500));
        players.add(new Player("Player 3", Color.GOLD, 1500));
        players.add(new Player("Player 4", Color.MEDIUMSEAGREEN, 1500));
        return players;
    }
}
