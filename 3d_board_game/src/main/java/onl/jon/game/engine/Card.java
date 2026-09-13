package onl.jon.game.engine;

import onl.jon.game.model.Player;

public class Card {
    public interface Action {
        void apply(GameEngine engine, Player player);
    }

    private final String description;
    private final Action action;

    public Card(String description, Action action) {
        this.description = description;
        this.action = action;
    }

    public String getDescription() {
        return description;
    }

    public void apply(GameEngine engine, Player player) {
        action.apply(engine, player);
    }
}
