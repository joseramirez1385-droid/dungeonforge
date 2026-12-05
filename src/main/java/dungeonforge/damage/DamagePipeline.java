package dungeonforge.damage;

import java.util.ArrayList;
import java.util.List;

public class DamagePipeline {
    private final List<DamageStep> steps = new ArrayList<>();

    public static DamagePipeline standard() {
        return new DamagePipeline()
                .then(new StateMultiplierStep())
                .then(new RangedPenaltyStep())
                .then(new DefenseStep())
                .then(new MinimumDamageStep());
    }

    public DamagePipeline then(DamageStep step) {
        if (step == null) throw new IllegalArgumentException("A pipeline step cannot be null.");
        steps.add(step);
        return this;
    }

    public int resolve(Hit hit) {
        int amount = hit.attacker().getAttackPower();
        for (DamageStep step : steps) amount = step.apply(hit, amount);
        return amount;
    }

    public int[] trace(Hit hit) {
        int[] out = new int[steps.size() + 1];
        out[0] = hit.attacker().getAttackPower();
        for (int i = 0; i < steps.size(); i++) out[i + 1] = steps.get(i).apply(hit, out[i]);
        return out;
    }

    public List<String> stepNames() {
        List<String> names = new ArrayList<>();
        for (DamageStep step : steps) names.add(step.name());
        return names;
    }

    public int size() { return steps.size(); }
}
