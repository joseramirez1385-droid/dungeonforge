package dungeonforge.damage;

public class MinimumDamageStep implements DamageStep {
    @Override
    public int apply(Hit hit, int amount) { return Math.max(1, amount); }
}
