package onl.jon.game.engine;

public class RollResult {
    public final int die1;
    public final int die2;

    public RollResult(int die1, int die2) {
        this.die1 = die1;
        this.die2 = die2;
    }

    public int sum() {
        return die1 + die2;
    }

    public boolean isDoubles() {
        return die1 == die2;
    }
}
