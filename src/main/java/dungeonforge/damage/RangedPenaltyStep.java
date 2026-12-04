package dungeonforge.damage;

public class RangedPenaltyStep implements DamageStep {
    private static final double RANGED_FACTOR = 0.8;

    @Override
    public int apply(Hit hit, int amount) {
        return hit.isRanged() ? (int) Math.round(amount * RANGED_FACTOR) : amount;
    }
}
