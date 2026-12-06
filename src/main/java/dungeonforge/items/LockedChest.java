package dungeonforge.items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

public final class LockedChest implements Item {
    private final Chest subject;
    private final String lockId;
    private boolean locked = true;

    public LockedChest(Chest subject, String lockId) {
        if (subject == null) throw new NullPointerException("a lock needs something to guard");
        this.subject = subject;
        this.lockId = lockId;
    }

    public boolean isLocked() { return locked; }

    public boolean unlock(Key key) {
        if (key != null && lockId.equals(key.opens())) locked = false;
        return !locked ;
    }

    @Override
    public String getName() { return this.subject.getName(); }

    @Override
    public double getWeight() { return this.subject.getWeight();}

    @Override
    public int getValue() { return locked ? 0 : this.subject.getValue(); }

    @Override
    public Iterator<Item> children() {
        return locked ? Collections.emptyIterator() : subject.children();
    }

    @Override
    public String describe() {
        if (!locked) return subject.describe();
        return subject.getName() + " (locked, " + String.format("%.1f", getWeight()) + "kg)";
    }

    public Runnable memento() {
        boolean wasLocked = locked;
        List<Item> held = new ArrayList<>(subject.getContents());
        return () -> {
            locked = wasLocked;
            subject.getContents().clear();
            subject.getContents().addAll(held);
        };
    }
}
