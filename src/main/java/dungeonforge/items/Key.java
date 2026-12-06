package dungeonforge.items;

import java.util.Objects;

public final class Key implements Item {
    private final String name;
    private final String opens;

    public Key(String name, String opens) {
        this.name = name;
        this.opens = opens;
    }

    @Override public String getName() { return name; }
    @Override public double getWeight() { return 0.1; }
    @Override public int getValue() { return 0; }

    public String opens() { return opens; }


    @Override
    public String describe() {
        return name + " (" + getWeight() + "kg)";
    }
}
