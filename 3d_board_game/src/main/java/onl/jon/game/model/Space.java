package onl.jon.game.model;

public class Space {
    private final int position;
    private final String name;
    private final SpaceType type;
    private final ColorGroup colorGroup;
    private final int price;
    private final int baseRent;
    private Player owner;

    public Space(int position, String name, SpaceType type, ColorGroup colorGroup, int price) {
        this.position = position;
        this.name = name;
        this.type = type;
        this.colorGroup = colorGroup;
        this.price = price;
        this.baseRent = type == SpaceType.PROPERTY ? Math.max(2, price / 10) : 0;
    }

    public int getPosition() {
        return position;
    }

    public String getName() {
        return name;
    }

    public SpaceType getType() {
        return type;
    }

    public ColorGroup getColorGroup() {
        return colorGroup;
    }

    /** For PROPERTY/RAILROAD/UTILITY this is the purchase price; for TAX this is the amount due. */
    public int getPrice() {
        return price;
    }

    public int getBaseRent() {
        return baseRent;
    }

    public Player getOwner() {
        return owner;
    }

    public void setOwner(Player owner) {
        this.owner = owner;
    }

    public boolean isOwnable() {
        return type == SpaceType.PROPERTY || type == SpaceType.RAILROAD || type == SpaceType.UTILITY;
    }
}
