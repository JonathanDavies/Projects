package onl.jon.game.engine;

import onl.jon.game.model.Board;
import onl.jon.game.model.ColorGroup;
import onl.jon.game.model.Player;
import onl.jon.game.model.Space;
import onl.jon.game.model.SpaceType;

import java.util.ArrayList;
import java.util.List;

public class GameEngine {

    private final List<Space> board;
    private final List<Player> players;
    private final Dice dice = new Dice();
    private final CardDeck chanceDeck = CardDeck.chanceDeck();
    private final CardDeck communityChestDeck = CardDeck.communityChestDeck();
    private final List<String> log = new ArrayList<>();
    private int currentPlayerIndex = 0;
    private int lastDiceSum = 7;
    private boolean gameOver = false;

    public GameEngine(List<Space> board, List<Player> players) {
        this.board = board;
        this.players = players;
    }

    public List<Space> getBoard() {
        return board;
    }

    public List<Player> getPlayers() {
        return players;
    }

    public Player getCurrentPlayer() {
        return players.get(currentPlayerIndex);
    }

    public Space getCurrentSpace() {
        return board.get(getCurrentPlayer().getPosition());
    }

    /** Returns and clears any log messages accumulated since the last call. */
    public List<String> drainLog() {
        List<String> copy = new ArrayList<>(log);
        log.clear();
        return copy;
    }

    public boolean canBuyCurrentSpace() {
        Space s = getCurrentSpace();
        Player p = getCurrentPlayer();
        return !p.isInJail() && s.isOwnable() && s.getOwner() == null && p.getMoney() >= s.getPrice();
    }

    public void buyCurrentProperty() {
        if (!canBuyCurrentSpace()) {
            return;
        }
        Space s = getCurrentSpace();
        Player p = getCurrentPlayer();
        p.addMoney(-s.getPrice());
        s.setOwner(p);
        p.addProperty(s);
        log.add(p.getName() + " bought " + s.getName() + " for $" + s.getPrice());
    }

    public RollResult rollAndMove() {
        Player player = getCurrentPlayer();
        int[] vals = dice.roll();
        RollResult result = new RollResult(vals[0], vals[1]);
        lastDiceSum = result.sum();

        if (player.isInJail()) {
            if (result.isDoubles()) {
                player.setInJail(false);
                log.add(player.getName() + " rolled doubles and got out of jail!");
                movePlayerBySteps(player, result.sum());
            } else {
                player.incrementJailTurns();
                if (player.getJailTurns() >= 3) {
                    player.addMoney(-50);
                    player.setInJail(false);
                    log.add(player.getName() + " paid $50 bail after 3 failed attempts and is free.");
                    movePlayerBySteps(player, result.sum());
                } else {
                    log.add(player.getName() + " is stuck in jail (attempt " + player.getJailTurns() + "/3, rolled "
                            + result.sum() + ", needed doubles).");
                }
            }
        } else {
            movePlayerBySteps(player, result.sum());
        }
        return result;
    }

    private void movePlayerBySteps(Player player, int steps) {
        int oldPos = player.getPosition();
        int newPos = (oldPos + steps) % board.size();
        if (oldPos + steps >= board.size()) {
            player.addMoney(200);
            log.add(player.getName() + " passed GO and collected $200");
        }
        player.setPosition(newPos);
        Space space = board.get(newPos);
        log.add(player.getName() + " landed on " + space.getName());
        resolveLanding(player, space);
    }

    public void movePlayerTo(Player player, int targetPosition, boolean collectGoIfPassed) {
        int oldPos = player.getPosition();
        if (collectGoIfPassed && targetPosition <= oldPos) {
            player.addMoney(200);
            log.add(player.getName() + " passed GO and collected $200");
        }
        player.setPosition(targetPosition);
        Space space = board.get(targetPosition);
        log.add(player.getName() + " moves to " + space.getName());
        resolveLanding(player, space);
    }

    public void sendToJail(Player player) {
        player.setPosition(Board.JAIL_POSITION);
        player.setInJail(true);
        log.add(player.getName() + " was sent to Jail!");
    }

    public void payAllPlayers(Player payer, int amount) {
        for (Player other : players) {
            if (other != payer && !other.isBankrupt()) {
                payer.addMoney(-amount);
                other.addMoney(amount);
            }
        }
        log.add(payer.getName() + " paid $" + amount + " to each other player");
        checkBankrupt(payer, null);
    }

    private void resolveLanding(Player player, Space space) {
        switch (space.getType()) {
            case GO:
            case FREE_PARKING:
            case JAIL:
                break;
            case GO_TO_JAIL:
                sendToJail(player);
                break;
            case TAX:
                player.addMoney(-space.getPrice());
                log.add(player.getName() + " paid $" + space.getPrice() + " in tax");
                checkBankrupt(player, null);
                break;
            case CHANCE: {
                Card card = chanceDeck.draw();
                log.add("Chance: " + card.getDescription());
                card.apply(this, player);
                checkBankrupt(player, null);
                break;
            }
            case COMMUNITY_CHEST: {
                Card card = communityChestDeck.draw();
                log.add("Community Chest: " + card.getDescription());
                card.apply(this, player);
                checkBankrupt(player, null);
                break;
            }
            case PROPERTY:
            case RAILROAD:
            case UTILITY:
                handleOwnableSpace(player, space);
                break;
        }
    }

    private void handleOwnableSpace(Player player, Space space) {
        Player owner = space.getOwner();
        if (owner == null) {
            log.add(space.getName() + " is unowned. Price: $" + space.getPrice());
        } else if (owner != player) {
            int rent = calculateRent(space, owner);
            player.addMoney(-rent);
            owner.addMoney(rent);
            log.add(player.getName() + " paid $" + rent + " rent to " + owner.getName());
            checkBankrupt(player, owner);
        } else {
            log.add(player.getName() + " already owns this property");
        }
    }

    private int calculateRent(Space space, Player owner) {
        switch (space.getType()) {
            case PROPERTY: {
                int rent = space.getBaseRent();
                if (ownsAllInGroup(owner, space.getColorGroup())) {
                    rent *= 2;
                }
                return rent;
            }
            case RAILROAD: {
                long count = board.stream()
                        .filter(s -> s.getType() == SpaceType.RAILROAD && owner.equals(s.getOwner()))
                        .count();
                return 25 * (1 << (int) (count - 1));
            }
            case UTILITY: {
                long count = board.stream()
                        .filter(s -> s.getType() == SpaceType.UTILITY && owner.equals(s.getOwner()))
                        .count();
                return lastDiceSum * (count >= 2 ? 10 : 4);
            }
            default:
                return 0;
        }
    }

    private boolean ownsAllInGroup(Player owner, ColorGroup group) {
        if (!group.isPropertyGroup()) {
            return false;
        }
        return board.stream()
                .filter(s -> s.getColorGroup() == group)
                .allMatch(s -> owner.equals(s.getOwner()));
    }

    private void checkBankrupt(Player debtor, Player creditor) {
        if (debtor.getMoney() < 0 && !debtor.isBankrupt()) {
            debtor.setBankrupt(true);
            debtor.releaseProperties();
            log.add(debtor.getName() + " is bankrupt and out of the game!");
            long remaining = players.stream().filter(p -> !p.isBankrupt()).count();
            if (remaining <= 1) {
                gameOver = true;
            }
        }
    }

    public void endTurn() {
        if (gameOver) {
            return;
        }
        int size = players.size();
        for (int i = 1; i <= size; i++) {
            int idx = (currentPlayerIndex + i) % size;
            if (!players.get(idx).isBankrupt()) {
                currentPlayerIndex = idx;
                break;
            }
        }
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public Player getWinner() {
        return players.stream().filter(p -> !p.isBankrupt()).findFirst().orElse(null);
    }
}
