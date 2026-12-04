package dungeonforge.core;

import dungeonforge.behavior.Action;
import dungeonforge.behavior.CombatStrategy;
import dungeonforge.config.GameConfig;
import dungeonforge.damage.DamagePipeline;
import dungeonforge.damage.Hit;
import dungeonforge.events.EventBus;
import dungeonforge.events.EventType;
import dungeonforge.events.GameEvent;
import dungeonforge.states.DeadState;
import dungeonforge.states.MonsterState;

import java.util.ArrayList;
import java.util.List;

/**
 * WEEK 5 -- strategies decide HOW a monster fights.
 * WEEK 7 -- one round at a time, because a human is typing.
 *
 * WEEK 8 -- the lifecycle that used to be a String field plus conditionals in three places is
 * now a MonsterState object. The TODOs that described that old design have been removed: they
 * outlived the code they were about, which is its own small lesson.
 */
public class Combat {

    private final EventBus bus;
    private final DamagePipeline pipeline;

    public Combat(EventBus bus) {
        this.bus = bus;
        this.pipeline = DamagePipeline.standard();
    }

    public Combat(EventBus bus, DamagePipeline pipeline) {
        this.bus = bus;
        this.pipeline =  pipeline;
    }

    public DamagePipeline getPipeline() { return pipeline; }

    /** One round of MONSTER actions. */
    public void monsterTurns(Player player, Room room) {
        for (Monster m : livingMonsters(room)) {
            monsterActs(m, player, room);

            MonsterState before = m.getState();
            CombatStrategy tacticsBefore = m.getStrategy();

            m.setState(before.next(m, player));

            if (m.getStrategy() != tacticsBefore) {
                bus.publish(GameEvent.of(EventType.STRATEGY_CHANGED,
                        "name", m.getName(), "from", tacticsBefore.name(), "to", m.getStrategy().name()));
            }
            if (m.getState() != before) {
                bus.publish(GameEvent.of(EventType.MONSTER_STATE_CHANGED,
                        "name" , m.getName(),
                        "from", before.label(),
                        "to", m.getState().label()));
            }
            if (!player.isAlive()) break;
        }
        if (!player.isAlive()) {
            bus.publish(GameEvent.of(EventType.PLAYER_DIED));
        } else if (!hasLiving(room)) {
            bus.publish(GameEvent.of(EventType.ROOM_CLEARED, "room", room.getId()));
        }
    }

    /** Whether a monster may act is the STATE's answer, not a conditional here. */
    private void monsterActs(Monster m, Player player, Room room) {
        if (!m.getState().canAct()) return;
        if (m.getStrategy() == null) return;

        Action action = m.getStrategy().chooseAction(m, player, room);
        if (action == null) return;

        switch (action.getType()) {
            case ATTACK, RANGED_ATTACK -> {
                int dmg = pipeline.resolve(new Hit(m, player, action.getType()));
                player.takeDamage(dmg);
                bus.publish(GameEvent.of(EventType.DAMAGE_TAKEN,
                        "source", m.getName(), "amount", dmg, "flavor", action.getFlavor()));
            }
            case FLEE -> {
                room.getMonsters().remove(m);
                bus.publish(GameEvent.of(EventType.MONSTER_FLED, "name", m.getName()));
            }
            case HEAL_ALLY -> {
                if (action.getTarget() != null) {
                    action.getTarget().heal(5);
                    bus.publish(GameEvent.of(EventType.MONSTER_HEALED,
                            "healer", m.getName(), "target", action.getTarget().getName()));
                }
            }
            case WAIT -> bus.publish(GameEvent.message(action.getFlavor()));
        }
    }


    public void playerStrikes(Player player, Monster target) {
        int damage = player.getAttackPower();
        target.takeDamage(damage);
        bus.publish(GameEvent.of(EventType.DAMAGE_DEALT,
                "target", target.getName(), "amount", damage));

        // WEEK 9 (PROVIDED) -- ONE line, and it covers every enchantment that will ever exist,
        // because Combat never learns their names. It asks the player; the player asks the
        // weapon; the weapon asks whatever it wraps. Nothing here changes in Part C.
        int drained = player.lifesteal();
        if (drained > 0) {
            player.heal(drained);
            bus.publish(GameEvent.of(EventType.PLAYER_HEALED, "amount", drained));
        }

        if (!target.isAlive()) {
            target.setState(new DeadState());
            player.addXp(target.getXpReward());
            player.addGold(target.getXpReward() * 2);
            bus.publish(GameEvent.of(EventType.MONSTER_DIED,
                    "name", target.getName(), "xp", target.getXpReward()));
            bus.publish(GameEvent.of(EventType.XP_GAINED, "amount", target.getXpReward()));
            bus.publish(GameEvent.of(EventType.GOLD_GAINED, "amount", target.getXpReward() * 2));
        }
    }

    public Monster firstLivingIn(Room room) { return firstLiving(room); }

    private boolean hasLiving(Room room) { return firstLiving(room) != null; }

    private Monster firstLiving(Room room) {
        for (Monster m : room.getMonsters()) if (m.isAlive()) return m;
        return null;
    }

    private List<Monster> livingMonsters(Room room) {
        List<Monster> out = new ArrayList<>();
        for (Monster m : room.getMonsters()) if (m.isAlive()) out.add(m);
        return out;
    }

    /** Between rooms the player catches their breath. The dead do not catch their breath. */
    public static void restAfterRoom(Player player) {
        if (!player.isAlive()) return;
        player.heal(GameConfig.getInstance().getInt("restHealPerRoom"));
    }
}
