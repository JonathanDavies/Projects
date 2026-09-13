package onl.jon.game.engine;

import java.util.Random;

public class Dice {
    private final Random random = new Random();

    public int[] roll() {
        return new int[]{1 + random.nextInt(6), 1 + random.nextInt(6)};
    }
}
