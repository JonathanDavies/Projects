package onl.jon.game.model;

import java.util.ArrayList;
import java.util.List;

import static onl.jon.game.model.SpaceType.CHANCE;
import static onl.jon.game.model.SpaceType.COMMUNITY_CHEST;
import static onl.jon.game.model.SpaceType.FREE_PARKING;
import static onl.jon.game.model.SpaceType.GO;
import static onl.jon.game.model.SpaceType.GO_TO_JAIL;
import static onl.jon.game.model.SpaceType.JAIL;
import static onl.jon.game.model.SpaceType.PROPERTY;
import static onl.jon.game.model.SpaceType.TAX;
import static onl.jon.game.model.ColorGroup.BROWN;
import static onl.jon.game.model.ColorGroup.DARK_BLUE;
import static onl.jon.game.model.ColorGroup.GREEN;
import static onl.jon.game.model.ColorGroup.LIGHT_BLUE;
import static onl.jon.game.model.ColorGroup.NONE;
import static onl.jon.game.model.ColorGroup.ORANGE;
import static onl.jon.game.model.ColorGroup.PINK;
import static onl.jon.game.model.ColorGroup.RED;
import static onl.jon.game.model.ColorGroup.YELLOW;

public class Board {

    public static List<Space> createStandardBoard() {
        List<Space> s = new ArrayList<>();
        s.add(new Space(0, "GO", GO, NONE, 0));
        s.add(new Space(1, "Old Kent Road", PROPERTY, BROWN, 60));
        s.add(new Space(2, "Community Chest", COMMUNITY_CHEST, NONE, 0));
        s.add(new Space(3, "Whitechapel Road", PROPERTY, BROWN, 60));
        s.add(new Space(4, "Income Tax", TAX, NONE, 200));
        s.add(new Space(5, "King's Cross Station", SpaceType.RAILROAD, ColorGroup.RAILROAD, 200));
        s.add(new Space(6, "The Angel Islington", PROPERTY, LIGHT_BLUE, 100));
        s.add(new Space(7, "Chance", CHANCE, NONE, 0));
        s.add(new Space(8, "Euston Road", PROPERTY, LIGHT_BLUE, 100));
        s.add(new Space(9, "Pentonville Road", PROPERTY, LIGHT_BLUE, 120));
        s.add(new Space(10, "Jail / Just Visiting", JAIL, NONE, 0));
        s.add(new Space(11, "Pall Mall", PROPERTY, PINK, 140));
        s.add(new Space(12, "Electric Company", SpaceType.UTILITY, ColorGroup.UTILITY, 150));
        s.add(new Space(13, "Whitehall", PROPERTY, PINK, 140));
        s.add(new Space(14, "Northumberland Avenue", PROPERTY, PINK, 160));
        s.add(new Space(15, "Marylebone Station", SpaceType.RAILROAD, ColorGroup.RAILROAD, 200));
        s.add(new Space(16, "Bow Street", PROPERTY, ORANGE, 180));
        s.add(new Space(17, "Community Chest", COMMUNITY_CHEST, NONE, 0));
        s.add(new Space(18, "Marlborough Street", PROPERTY, ORANGE, 180));
        s.add(new Space(19, "Vine Street", PROPERTY, ORANGE, 200));
        s.add(new Space(20, "Free Parking", FREE_PARKING, NONE, 0));
        s.add(new Space(21, "Strand", PROPERTY, RED, 220));
        s.add(new Space(22, "Chance", CHANCE, NONE, 0));
        s.add(new Space(23, "Fleet Street", PROPERTY, RED, 220));
        s.add(new Space(24, "Trafalgar Square", PROPERTY, RED, 240));
        s.add(new Space(25, "Fenchurch St. Station", SpaceType.RAILROAD, ColorGroup.RAILROAD, 200));
        s.add(new Space(26, "Leicester Square", PROPERTY, YELLOW, 260));
        s.add(new Space(27, "Coventry Street", PROPERTY, YELLOW, 260));
        s.add(new Space(28, "Water Works", SpaceType.UTILITY, ColorGroup.UTILITY, 150));
        s.add(new Space(29, "Piccadilly", PROPERTY, YELLOW, 280));
        s.add(new Space(30, "Go To Jail", GO_TO_JAIL, NONE, 0));
        s.add(new Space(31, "Regent Street", PROPERTY, GREEN, 300));
        s.add(new Space(32, "Oxford Street", PROPERTY, GREEN, 300));
        s.add(new Space(33, "Community Chest", COMMUNITY_CHEST, NONE, 0));
        s.add(new Space(34, "Bond Street", PROPERTY, GREEN, 320));
        s.add(new Space(35, "Liverpool St. Station", SpaceType.RAILROAD, ColorGroup.RAILROAD, 200));
        s.add(new Space(36, "Chance", CHANCE, NONE, 0));
        s.add(new Space(37, "Park Lane", PROPERTY, DARK_BLUE, 350));
        s.add(new Space(38, "Super Tax", TAX, NONE, 100));
        s.add(new Space(39, "Mayfair", PROPERTY, DARK_BLUE, 400));
        return s;
    }

    public static final int JAIL_POSITION = 10;

    private Board() {
    }
}
