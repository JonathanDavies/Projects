package onl.jon.game.view;

import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SubScene;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Transform;
import javafx.scene.transform.Translate;

/**
 * An orbit camera with pan and zoom, built as a chain of nested groups so each control (pan,
 * yaw, pitch, distance) is an unambiguous, independent transform:
 * pivot (pan) -> yaw (azimuth) -> pitch (elevation) -> camera (pulled back by distance).
 * <p>
 * Left-drag orbits, right-drag (or shift + left-drag) pans, scroll zooms.
 * <p>
 * Note: no light is attached to this rig, deliberately. A camera-mounted PointLight here once
 * caused a hard-edged region of the board to render pure black outside its reach, and a
 * fixed-position PointLight elsewhere in the scene caused small geometry to render partially
 * black too — see MonopolyApp for the lighting setup, which sticks to ambient-only for that
 * reason. Ambient light doesn't depend on surface angle, so the board is lit evenly and
 * identically at every orbit angle without any of these lighting-direction failure modes.
 */
public class CameraRig {

    private static final double DEFAULT_YAW = 20;
    private static final double DEFAULT_PITCH = -55;
    private static final double DEFAULT_DISTANCE = 1300;
    private static final double MIN_DISTANCE = 350;
    private static final double MAX_DISTANCE = 2400;
    private static final double MIN_PITCH = -85;
    // With ambient-only lighting (angle-independent), there's no lighting reason to restrict
    // shallow angles; this is purely to keep the board from looking like an edge-on sliver.
    private static final double MAX_PITCH = -18;

    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final Translate panTranslate = new Translate(0, 0, 0);
    private final Rotate yawRotate = new Rotate(DEFAULT_YAW, Rotate.Y_AXIS);
    private final Rotate pitchRotate = new Rotate(DEFAULT_PITCH, Rotate.X_AXIS);
    private final Group pivotGroup = new Group();
    private final Group yawGroup = new Group();
    private final Group pitchGroup = new Group();

    private double distance = DEFAULT_DISTANCE;
    private double lastX;
    private double lastY;

    public CameraRig() {
        // Near/far clip planes are kept tight (not e.g. 0.1-6000) on purpose: the depth buffer's
        // precision is concentrated close to the near plane and gets sparse toward the far plane,
        // so a huge near:far ratio starves far-away geometry of precision. That caused a visible
        // dithered/striped z-fighting artifact on tiles far from the camera, between surfaces only
        // fractions of a unit apart (e.g. a color band sitting just above a tile). The whole board
        // only spans ~1000 units and the camera never goes past MAX_DISTANCE, so there's no need
        // for a wide range here — verified by direct render comparison (0.1/6000 vs 5/3000).
        camera.setNearClip(5);
        camera.setFarClip(3000);
        camera.setTranslateZ(-distance);

        pitchGroup.getTransforms().add(pitchRotate);
        pitchGroup.getChildren().add(camera);

        yawGroup.getTransforms().add(yawRotate);
        yawGroup.getChildren().add(pitchGroup);

        pivotGroup.getTransforms().add(panTranslate);
        pivotGroup.getChildren().add(yawGroup);
    }

    /** The node to add to the 3D scene graph (contains the camera). */
    public Group getNode() {
        return pivotGroup;
    }

    public PerspectiveCamera getCamera() {
        return camera;
    }

    public void attachControls(SubScene subScene) {
        subScene.setOnMousePressed(e -> {
            lastX = e.getSceneX();
            lastY = e.getSceneY();
        });
        subScene.setOnMouseDragged(e -> {
            double dx = e.getSceneX() - lastX;
            double dy = e.getSceneY() - lastY;
            boolean panMode = e.isSecondaryButtonDown() || e.isMiddleButtonDown() || e.isShiftDown();
            if (panMode) {
                panBy(dx, dy);
            } else {
                orbit(dx, dy);
            }
            lastX = e.getSceneX();
            lastY = e.getSceneY();
        });
        subScene.setOnScroll(e -> zoom(e.getDeltaY()));
        subScene.setOnZoom(e -> zoom((e.getZoomFactor() - 1) * 500));
    }

    private void orbit(double dx, double dy) {
        yawRotate.setAngle(yawRotate.getAngle() + dx * 0.3);
        double newPitch = pitchRotate.getAngle() - dy * 0.3;
        pitchRotate.setAngle(clamp(newPitch, MIN_PITCH, MAX_PITCH));
    }

    /**
     * Pans the orbit pivot by a screen-space delta (positive dx = drag/move right,
     * positive dy = drag/move down). Public so it can be driven by mouse drag or by
     * fixed-step on-screen buttons.
     */
    public void panBy(double dx, double dy) {
        // Use the yaw group's own transform to get world-space right/forward vectors, so panning
        // always feels screen-relative regardless of the current orbit angle.
        Transform t = yawGroup.getLocalToSceneTransform();
        Point3D right = t.deltaTransform(1, 0, 0).normalize();
        Point3D forward = t.deltaTransform(0, 0, 1).normalize();
        double scale = (distance / DEFAULT_DISTANCE) * 1.1;
        double moveX = (-right.getX() * dx - forward.getX() * dy) * scale;
        double moveZ = (-right.getZ() * dx - forward.getZ() * dy) * scale;
        panTranslate.setX(panTranslate.getX() + moveX);
        panTranslate.setZ(panTranslate.getZ() + moveZ);
    }

    private void zoom(double deltaY) {
        distance = clamp(distance - deltaY, MIN_DISTANCE, MAX_DISTANCE);
        camera.setTranslateZ(-distance);
    }

    public void resetView() {
        panTranslate.setX(0);
        panTranslate.setY(0);
        panTranslate.setZ(0);
        yawRotate.setAngle(DEFAULT_YAW);
        pitchRotate.setAngle(DEFAULT_PITCH);
        distance = DEFAULT_DISTANCE;
        camera.setTranslateZ(-distance);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
