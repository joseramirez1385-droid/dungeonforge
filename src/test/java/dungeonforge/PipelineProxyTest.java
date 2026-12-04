package dungeonforge;

import dungeonforge.behavior.Action;
import dungeonforge.behavior.AggressiveStrategy;
import dungeonforge.config.GameConfig;
import dungeonforge.config.RandomSource;
import dungeonforge.core.Combat;
import dungeonforge.core.Monster;
import dungeonforge.core.Player;
import dungeonforge.core.Room;
import dungeonforge.damage.DamagePipeline;
import dungeonforge.damage.DamageStep;
import dungeonforge.damage.Hit;
import dungeonforge.damage.MinimumDamageStep;
import dungeonforge.damage.RangedPenaltyStep;
import dungeonforge.damage.StateMultiplierStep;
import dungeonforge.events.EventBus;
import dungeonforge.events.EventType;
import dungeonforge.events.GameEvent;
import dungeonforge.states.EnragedState;
import dungeonforge.states.FleeingState;
import dungeonforge.states.HuntingState;
import dungeonforge.states.MonsterState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Week 14: Pipeline and Proxy. One file for the sprint; each story adds its own section and
 * says so when it has to change a test an earlier story wrote.
 */
public class PipelineProxyTest {

    private Player player;

    @BeforeEach
    void setUp() {
        GameConfig.resetForTests();
        RandomSource.resetForTests();
        player = new Player("Tester");
    }

    // ---------------------------------------------------------------- helpers

    private static String codeOnly(String src) {
        return src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    private static String source(String relPath) throws Exception {
        return codeOnly(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/java/dungeonforge/" + relPath)));
    }

    private static int countOf(String haystack, String needle) {
        int n = 0, at = 0;
        while ((at = haystack.indexOf(needle, at)) >= 0) { n++; at += needle.length(); }
        return n;
    }

    private static Monster monster(int attack, MonsterState state) {
        Monster m = new Monster("Test Ghoul", 30, attack, 5);
        m.setStrategy(new AggressiveStrategy());
        m.restoreState(state);
        return m;
    }

    /** The three rules Week 13 had, in the order Week 13 applied them. */
    private static DamagePipeline week13Rules() {
        return new DamagePipeline()
                .then(new StateMultiplierStep())
                .then(new RangedPenaltyStep())
                .then(new MinimumDamageStep());
    }

    /** Week 13's arithmetic, copied out of Combat before US-11.1 deleted it. The oracle. */
    private static int week13Damage(int attack, double multiplier, boolean ranged) {
        int melee = Math.max(1, (int) Math.round(attack * multiplier));
        return ranged ? Math.max(1, (int) Math.round(melee * 0.8)) : melee;
    }

    // ===================== US-11.1 : the damage pipeline =====================

    @Test
    void theThreeStepsReproduceWeek13ForEveryAttackStateAndKind() {
        MonsterState[] states = { new HuntingState(), new EnragedState(), new FleeingState() };
        DamagePipeline rules = week13Rules();
        int compared = 0;
        for (MonsterState state : states) {
            for (int attack = 1; attack <= 40; attack++) {
                Monster m = monster(attack, state);
                for (Action.Type kind : new Action.Type[] {Action.Type.ATTACK, Action.Type.RANGED_ATTACK}) {
                    int expected = week13Damage(attack, state.damageMultiplier(),
                            kind == Action.Type.RANGED_ATTACK);
                    assertEquals(expected, rules.resolve(new Hit(m, player, kind)),
                            state.label() + " attack " + attack + " " + kind);
                    compared++;
                }
            }
        }
        assertEquals(240, compared, "3 states x 40 attack values x 2 kinds");
    }

    @Test
    void theStandardPipelineListsItsRulesInOrder() {
        assertEquals(List.of("StateMultiplierStep", "RangedPenaltyStep", "MinimumDamageStep"),
                DamagePipeline.standard().stepNames());
    }

    @Test
    void traceShowsTheAmountBeforeAndAfterEveryStep() {
        DamagePipeline rules = week13Rules();
        Hit hit = new Hit(monster(10, new EnragedState()), player, Action.Type.RANGED_ATTACK);
        int[] trace = rules.trace(hit);
        assertEquals(rules.size() + 1, trace.length);
        assertArrayEquals(new int[] {10, 15, 12, 12}, trace, "10, x1.5, x0.8, floor of 1");
        assertEquals(rules.resolve(hit), trace[trace.length - 1]);
    }

    @Test
    void orderIsPartOfTheRules() {
        DamageStep doubled = (hit, amount) -> amount * 2;
        DamageStep minusThree = (hit, amount) -> amount - 3;
        Hit hit = new Hit(monster(10, new HuntingState()), player, Action.Type.ATTACK);
        assertEquals(17, new DamagePipeline().then(doubled).then(minusThree).resolve(hit));
        assertEquals(14, new DamagePipeline().then(minusThree).then(doubled).resolve(hit));
    }

    @Test
    void everyStepSeesEveryHitBecauseThisIsAPipelineAndNotAChain() {
        List<Action.Type> seen = new ArrayList<>();
        DamageStep witness = (hit, amount) -> { seen.add(hit.kind()); return amount; };
        DamagePipeline rules = week13Rules().then(witness);
        rules.resolve(new Hit(monster(8, new HuntingState()), player, Action.Type.ATTACK));
        rules.resolve(new Hit(monster(8, new HuntingState()), player, Action.Type.RANGED_ATTACK));
        assertEquals(List.of(Action.Type.ATTACK, Action.Type.RANGED_ATTACK), seen,
                "no earlier step can stop a later one from running");
    }

    @Test
    void aNullStepIsRefusedWhenItIsAddedNotWhenItIsRun() {
        assertThrows(IllegalArgumentException.class, () -> new DamagePipeline().then(null));
    }

    @Test
    void combatDealsWhateverThePipelineSays() {
        for (int verdict : new int[] {1, 7, 23}) {
            Player victim = new Player("Tester");
            EventBus bus = new EventBus();
            List<GameEvent> taken = new ArrayList<>();
            bus.subscribe(e -> { if (e.getType() == EventType.DAMAGE_TAKEN) taken.add(e); });
            Combat combat = new Combat(bus, new DamagePipeline().then((hit, amount) -> verdict));
            Room room = new Room("T");
            room.addMonster(monster(99, new HuntingState()));
            int before = victim.getHp();
            combat.monsterTurns(victim, room);
            assertEquals(1, taken.size());
            assertEquals(verdict, taken.get(0).getInt("amount"), "the event reports the pipeline's number");
            assertEquals(before - verdict, victim.getHp(), "and the player loses exactly that");
        }
    }

    @Test
    void combatNoLongerDoesDamageArithmeticOfItsOwn() throws Exception {
        String combat = source("core/Combat.java");
        assertEquals(0, countOf(combat, "damageFrom"), "the private helper is deleted, not bypassed");
        assertEquals(0, countOf(combat, "0.8"), "the ranged factor lives in RangedPenaltyStep");
        assertEquals(0, countOf(combat, "damageMultiplier"), "the state multiplier lives in a step");
        assertEquals(1, countOf(combat, "player.takeDamage("), "one place hurts the player, not two");
    }
}
