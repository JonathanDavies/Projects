package onl.jon.game.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CardDeck {
    private final List<Card> cards;
    private int index = 0;

    public CardDeck(List<Card> cards) {
        this.cards = new ArrayList<>(cards);
        Collections.shuffle(this.cards);
    }

    public Card draw() {
        if (index >= cards.size()) {
            Collections.shuffle(cards);
            index = 0;
        }
        return cards.get(index++);
    }

    public static CardDeck chanceDeck() {
        List<Card> cards = new ArrayList<>();
        cards.add(new Card("Advance to Go (Collect $200)", (e, p) -> e.movePlayerTo(p, 0, true)));
        cards.add(new Card("Advance to Mayfair", (e, p) -> e.movePlayerTo(p, 39, true)));
        cards.add(new Card("Advance to Trafalgar Square", (e, p) -> e.movePlayerTo(p, 24, true)));
        cards.add(new Card("Advance to Pall Mall", (e, p) -> e.movePlayerTo(p, 11, true)));
        cards.add(new Card("Go to Jail", (e, p) -> e.sendToJail(p)));
        cards.add(new Card("Bank pays you a dividend of $50", (e, p) -> p.addMoney(50)));
        cards.add(new Card("Pay poor tax of $15", (e, p) -> p.addMoney(-15)));
        cards.add(new Card("Your building loan matures, collect $150", (e, p) -> p.addMoney(150)));
        cards.add(new Card("You have been elected Chairman of the Board. Pay each player $50",
                (e, p) -> e.payAllPlayers(p, 50)));
        cards.add(new Card("Get out of Jail Free (used immediately if in jail)", (e, p) -> {
            if (p.isInJail()) {
                p.setInJail(false);
            }
        }));
        return new CardDeck(cards);
    }

    public static CardDeck communityChestDeck() {
        List<Card> cards = new ArrayList<>();
        cards.add(new Card("Advance to Go (Collect $200)", (e, p) -> e.movePlayerTo(p, 0, true)));
        cards.add(new Card("Bank error in your favor, collect $200", (e, p) -> p.addMoney(200)));
        cards.add(new Card("Doctor's fees, pay $50", (e, p) -> p.addMoney(-50)));
        cards.add(new Card("From sale of stock, collect $50", (e, p) -> p.addMoney(50)));
        cards.add(new Card("Go to Jail", (e, p) -> e.sendToJail(p)));
        cards.add(new Card("Holiday fund matures, receive $100", (e, p) -> p.addMoney(100)));
        cards.add(new Card("Income tax refund, collect $20", (e, p) -> p.addMoney(20)));
        cards.add(new Card("Life insurance matures, collect $100", (e, p) -> p.addMoney(100)));
        cards.add(new Card("Pay hospital fees of $100", (e, p) -> p.addMoney(-100)));
        cards.add(new Card("You inherit $100", (e, p) -> p.addMoney(100)));
        return new CardDeck(cards);
    }
}
