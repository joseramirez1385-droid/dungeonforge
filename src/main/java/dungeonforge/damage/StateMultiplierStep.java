package dungeonforge.damage;

public class StateMultiplierStep implements DamageStep {
    @Override
    public int apply(Hit hit, int amount) {
        return (int) Math.round(amount * hit.attacker().getState().damageMultiplier());
    }
}
