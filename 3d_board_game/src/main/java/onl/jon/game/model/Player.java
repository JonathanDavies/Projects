package onl.jon.game.model;

import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

public class Player {
    private final String name;
    private final Color tokenColor;
    private int money;
    private int position;
    private boolean inJail;
    private int jailTurns;
    private boolean bankrupt;
    private final List<Space> properties = new ArrayList<>();

    public Player(String name, Color tokenColor, int startingMoney) {
        this.name = name;
        this.tokenColor = tokenColor;
        this.money = startingMoney;
        this.position = 0;
    }

    public String getName() {
        return name;
    }

    public Color getTokenColor() {
        return tokenColor;
    }

    public int getMoney() {
        return money;
    }

    public void addMoney(int amount) {
        this.money += amount;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public boolean isInJail() {
        return inJail;
    }

    public void setInJail(boolean inJail) {
        this.inJail = inJail;
        if (!inJail) {
            this.jailTurns = 0;
        }
    }

    public int getJailTurns() {
        return jailTurns;
    }

    public void incrementJailTurns() {
        this.jailTurns++;
    }

    public boolean isBankrupt() {
        return bankrupt;
    }

    public void setBankrupt(boolean bankrupt) {
        this.bankrupt = bankrupt;
    }

    public List<Space> getProperties() {
        return properties;
    }

    public void addProperty(Space space) {
        properties.add(space);
    }

    public void releaseProperties() {
        for (Space s : properties) {
            s.setOwner(null);
        }
        properties.clear();
    }
}
