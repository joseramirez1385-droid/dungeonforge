package dungeonforge.damage;

@FunctionalInterface
public interface DamageStep {
    int apply(Hit hit, int amount);

    default String name() { return getClass().getSimpleName(); }
}