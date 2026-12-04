package dungeonforge.damage;

import dungeonforge.behavior.Action;
import dungeonforge.core.Monster;
import dungeonforge.core.Player;

public record Hit(Monster attacker, Player defender, Action.Type kind) {

    public boolean isRanged() { return kind == Action.Type.RANGED_ATTACK; }
}
