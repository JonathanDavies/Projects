package onl.jon.game.view;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;

/**
 * A single 3D die: a white cube with black pips.
 * <p>
 * Rather than rotating a fixed cube and computing which face ends up "up" (easy to get a sign or
 * axis-order wrong — see this project's lighting/label history), {@link #setValue} always rebuilds
 * the pip layout so the requested value sits on the die's fixed local top (local -Y, since -Y is
 * "up" throughout this board's world). The tumble animation in {@link DiceView} only ever spins
 * this die through whole multiples of 360 degrees, so however it's rotated mid-roll, it always
 * comes back to rest at the identity orientation — meaning whatever {@link #setValue} baked onto
 * the top face is guaranteed to be the one actually facing up when it stops, regardless of spin
 * direction, axis order, or how many rotations were applied.
 */
class Die {
    private static final double SIZE = 40;
    private static final double HALF = SIZE / 2;
    private static final double PIP_OFFSET = HALF + 0.6;
    private static final double PIP_SPACING = 10;
    private static final double PIP_RADIUS = 3.6;

    private final Group spinGroup = new Group();
    private final Group faceContent = new Group();
    private final Rotate spinX = new Rotate(0, Rotate.X_AXIS);
    private final Rotate spinZ = new Rotate(0, Rotate.Z_AXIS);

    Die() {
        spinGroup.getTransforms().addAll(spinX, spinZ);
        spinGroup.getChildren().add(faceContent);
        setValue(1);
    }

    Group getNode() {
        return spinGroup;
    }

    Rotate getSpinX() {
        return spinX;
    }

    Rotate getSpinZ() {
        return spinZ;
    }

    void setValue(int topValue) {
        if (topValue < 1 || topValue > 6) {
            throw new IllegalArgumentException("die value must be 1-6: " + topValue);
        }
        faceContent.getChildren().clear();

        Box cube = new Box(SIZE, SIZE, SIZE);
        cube.setMaterial(new PhongMaterial(Color.WHITE));
        faceContent.getChildren().add(cube);

        int bottomValue = 7 - topValue;
        int[][] pairs = remainingPairs(topValue);

        addFace(topValue, 0, -PIP_OFFSET, 0, Axis.Y);
        addFace(bottomValue, 0, PIP_OFFSET, 0, Axis.Y);
        addFace(pairs[0][0], PIP_OFFSET, 0, 0, Axis.X);
        addFace(pairs[0][1], -PIP_OFFSET, 0, 0, Axis.X);
        addFace(pairs[1][0], 0, 0, PIP_OFFSET, Axis.Z);
        addFace(pairs[1][1], 0, 0, -PIP_OFFSET, Axis.Z);
    }

    /** The two complementary (sum-to-7) pairs left over once top/bottom are fixed, so every
     *  finished die is a legitimate one (opposite faces always sum to 7). */
    private int[][] remainingPairs(int top) {
        int bottom = 7 - top;
        int key = Math.min(top, bottom);
        return switch (key) {
            case 1 -> new int[][]{{2, 5}, {3, 4}};
            case 2 -> new int[][]{{1, 6}, {3, 4}};
            default -> new int[][]{{1, 6}, {2, 5}};
        };
    }

    private enum Axis {X, Y, Z}

    private void addFace(int value, double cx, double cy, double cz, Axis axis) {
        for (double[] uv : pipLayout(value)) {
            double u = uv[0] * PIP_SPACING;
            double v = uv[1] * PIP_SPACING;
            double px;
            double py;
            double pz;
            switch (axis) {
                case Y -> {
                    px = cx + u;
                    py = cy;
                    pz = cz + v;
                }
                case X -> {
                    px = cx;
                    py = cy + u;
                    pz = cz + v;
                }
                default -> {
                    px = cx + u;
                    py = cy + v;
                    pz = cz;
                }
            }
            Sphere pip = new Sphere(PIP_RADIUS);
            pip.setMaterial(new PhongMaterial(Color.web("#1a1a1a")));
            pip.setTranslateX(px);
            pip.setTranslateY(py);
            pip.setTranslateZ(pz);
            faceContent.getChildren().add(pip);
        }
    }

    /** Standard pip positions on a 3x3 grid (u, v each in {-1, 0, 1}). */
    private List<double[]> pipLayout(int value) {
        List<double[]> pts = new ArrayList<>();
        switch (value) {
            case 1 -> pts.add(new double[]{0, 0});
            case 2 -> {
                pts.add(new double[]{-1, -1});
                pts.add(new double[]{1, 1});
            }
            case 3 -> {
                pts.add(new double[]{-1, -1});
                pts.add(new double[]{0, 0});
                pts.add(new double[]{1, 1});
            }
            case 4 -> {
                pts.add(new double[]{-1, -1});
                pts.add(new double[]{-1, 1});
                pts.add(new double[]{1, -1});
                pts.add(new double[]{1, 1});
            }
            case 5 -> {
                pts.add(new double[]{-1, -1});
                pts.add(new double[]{-1, 1});
                pts.add(new double[]{0, 0});
                pts.add(new double[]{1, -1});
                pts.add(new double[]{1, 1});
            }
            case 6 -> {
                pts.add(new double[]{-1, -1});
                pts.add(new double[]{-1, 0});
                pts.add(new double[]{-1, 1});
                pts.add(new double[]{1, -1});
                pts.add(new double[]{1, 0});
                pts.add(new double[]{1, 1});
            }
            default -> throw new IllegalArgumentException("die value must be 1-6: " + value);
        }
        return pts;
    }
}
