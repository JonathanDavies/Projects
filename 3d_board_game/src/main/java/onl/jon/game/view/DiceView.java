package onl.jon.game.view;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.util.Duration;

import java.util.Random;

/** Two dice that appear and tumble when rolled, settling on the actual dice result. Hidden until
 *  the first roll of the game, then stays visible (showing the latest roll) for the rest of play. */
public class DiceView {

    private static final double SPIN_MS = 700;
    private static final double REST_Y = -45;
    private static final double DROP_START_Y = -150;

    private final Group root = new Group();
    private final Die die1 = new Die();
    private final Die die2 = new Die();
    private final Random random = new Random();

    public DiceView() {
        die1.getNode().setTranslateX(-26);
        die2.getNode().setTranslateX(26);
        die1.getNode().setTranslateY(REST_Y);
        die2.getNode().setTranslateY(REST_Y);
        root.getChildren().addAll(die1.getNode(), die2.getNode());
        root.setVisible(false);
    }

    public Group getNode() {
        return root;
    }

    /** Reveals the dice (if hidden), tumbles them, and settles showing the given values.
     *  Calls {@code onDone} once the animation finishes. */
    public void roll(int value1, int value2, Runnable onDone) {
        root.setVisible(true);
        die1.setValue(value1);
        die2.setValue(value2);

        ParallelTransition both = new ParallelTransition(buildTumble(die1), buildTumble(die2));
        both.setOnFinished(e -> onDone.run());
        both.play();
    }

    private ParallelTransition buildTumble(Die die) {
        // Always a whole number of full turns in each axis, so the die always comes back to rest
        // at the identity orientation — see Die's class doc for why that matters.
        double spinX = 360 * (2 + random.nextInt(2));
        double spinZ = 360 * (2 + random.nextInt(2)) * (random.nextBoolean() ? 1 : -1);

        Timeline spin = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(die.getSpinX().angleProperty(), 0),
                        new KeyValue(die.getSpinZ().angleProperty(), 0)),
                new KeyFrame(Duration.millis(SPIN_MS),
                        new KeyValue(die.getSpinX().angleProperty(), spinX, Interpolator.EASE_OUT),
                        new KeyValue(die.getSpinZ().angleProperty(), spinZ, Interpolator.EASE_OUT)));

        Timeline drop = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(die.getNode().translateYProperty(), DROP_START_Y)),
                new KeyFrame(Duration.millis(SPIN_MS * 0.6),
                        new KeyValue(die.getNode().translateYProperty(), REST_Y, Interpolator.EASE_OUT)));

        return new ParallelTransition(spin, drop);
    }
}
