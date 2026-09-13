package onl.jon.game.model;

import javafx.scene.paint.Color;

public enum ColorGroup {
    NONE(null),
    BROWN(Color.web("#8b4513")),
    LIGHT_BLUE(Color.web("#aee1f5")),
    PINK(Color.web("#d63384")),
    ORANGE(Color.web("#fd7e14")),
    RED(Color.web("#dc3545")),
    YELLOW(Color.web("#ffc107")),
    GREEN(Color.web("#198754")),
    DARK_BLUE(Color.web("#0d47a1")),
    RAILROAD(Color.web("#333333")),
    UTILITY(Color.web("#dddddd"));

    private final Color color;

    ColorGroup(Color color) {
        this.color = color;
    }

    public Color getColor() {
        return color;
    }

    public boolean isPropertyGroup() {
        return this != NONE && this != RAILROAD && this != UTILITY;
    }
}
