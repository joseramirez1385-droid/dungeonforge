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
import dungeonforge.items.*;
import dungeonforge.session.GameSession;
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
        assertEquals(List.of("StateMultiplierStep", "RangedPenaltyStep", "DefenseStep", "MinimumDamageStep"),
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

    // ===================== US-11.2 : defense and armor finally count =====================

    private static Armor plate(int defense) {
        return new Armor("Test Plate", 6.0, 60, defense);
    }

    @Test
    void defenseComesOffAfterTheMultipliersAndBeforeTheFloor() {
        int def = player.getDefense();
        assertTrue(def > 0, "config.json gives the player a defense; this test needs it to be real");
        Hit hit = new Hit(monster(10, new EnragedState()), player, Action.Type.ATTACK);
        assertArrayEquals(new int[] {10, 15, 15, 15 - def, 15 - def}, DamagePipeline.standard().trace(hit));
    }

    @Test
    void aBlowSmallerThanTheDefenseStillCostsOne() {
        player.wear(plate(50));
        for (int attack = 1; attack <= 40; attack++) {
            Hit hit = new Hit(monster(attack, new HuntingState()), player, Action.Type.ATTACK);
            assertEquals(1, DamagePipeline.standard().resolve(hit), "attack " + attack);
        }
    }

    @Test
    void wornArmorAddsToDefenseAndComesOffAgain() {
        int bare = player.getDefense();
        assertNull(player.wear(plate(4)), "nothing was worn before");
        assertEquals(bare + 4, player.getDefense());

        Armor second = plate(7);
        assertEquals(4, player.wear(second).getDefense(), "wear() hands back what it replaced");
        assertEquals(bare + 7, player.getDefense(), "armor replaces armor; it does not stack");
        assertTrue(player.describe().contains("DEF " + (bare + 7)),
                "the status line reports the total, not the base");
        assertSame(second, player.wear(null));
        assertEquals(bare, player.getDefense());
    }

    @Test
    void armorTakesExactlyItsDefenseOffEveryBlowThatClearsTheFloor() {
        Player armored = new Player("Armored");
        armored.wear(plate(4));
        DamagePipeline rules = DamagePipeline.standard();
        int strictlyLess = 0;

        for (int attack = 1; attack <= 40; attack++) {
            Monster m = monster(attack, new HuntingState());
            int bare = rules.resolve(new Hit(m, player, Action.Type.ATTACK));
            int worn = rules.resolve(new Hit(m, armored, Action.Type.ATTACK));
            assertEquals(Math.max(1, attack - player.getDefense() - 4), worn, "attack " + attack);
            assertTrue(worn <= bare);
            if (worn < bare) { strictlyLess++; }
        }
        assertTrue(strictlyLess >= 30, "armor has to matter for most blows, not for one");
    }

    @Test
    void equipPutsArmorOnAndUndoTakesItOffAgain() {
        GameSession s = GameSession.start("Tester");
        Armor a = plate(4);
        s.getPlayer().addItem(a);
        int bare = s.getPlayer().getDefense();
        s.runLine("equip test plate");
        assertSame(a, s.getPlayer().getWornArmor());
        assertEquals(bare + 4, s.getPlayer().getDefense());
        assertTrue(s.getPlayer().getInventory().contains(a), "worn armor is still carried, like a weapon");
        s.runLine("undo");
        assertNull(s.getPlayer().getWornArmor(), "undo has to know about armor or it is not undo");
        assertEquals(bare, s.getPlayer().getDefense());
    }

    @Test
    void equipStillRefusesWhatIsNeitherWeaponNorArmor() {
        GameSession s = GameSession.start("Tester");
        s.getPlayer().addItem(new Potion("Odd Tonic", 0.3, 5, 5));
        s.runLine("equip odd tonic");
        assertNull(s.getPlayer().getWornArmor());
        assertNull(s.getPlayer().getEquippedWeapon());
    }

    @Test
    void whatYouDropYouNoLongerWieldOrWear() {
        GameSession s = GameSession.start("Tester");
        Armor a = plate(4);
        BasicWeapon w = new BasicWeapon("Test Blade", 2.0, 10, 6);
        s.getPlayer().addItem(a);
        s.getPlayer().addItem(w);
        s.runLine("equip test plate");
        s.runLine("equip test blade");
        int armed = s.getPlayer().getAttackPower();
        s.runLine("drop test blade");
        assertNull(s.getPlayer().getEquippedWeapon(), "Week 13 let you drop a sword and keep swinging it");
        assertEquals(armed - 6, s.getPlayer().getAttackPower());
        s.runLine("drop test plate");
        assertNull(s.getPlayer().getWornArmor());
        s.runLine("undo");
        assertSame(a, s.getPlayer().getWornArmor(), "and undoing the drop puts it back on");
    }

    @Test
    void combatDidNotChangeToLearnAboutDefense() throws Exception {
        String combat = source("core/Combat.java");
        assertEquals(0, countOf(combat, "getDefense"), "the rule went into a step, not into Combat");
        assertEquals(0, countOf(combat, "Armor"));
        assertEquals(1, countOf(source("damage/DamagePipeline.java"), "new DefenseStep()"),
                "one line registers the rule, in the one place that lists the rules");
    }

    // ===================== US-11.3 : the lock on the hoard =====================

    private static Chest hoard() {
        Chest chest = new Chest("Test Hoard");
        chest.add(new Treasure("Test Gem", 0.2, 90));
        chest.add(new Treasure("Test Crown", 1.0, 300));
        return chest;
    }

    private static List<Item> drain(java.util.Iterator<Item> iterator) {
        List<Item> items = new ArrayList<>();
        while (iterator.hasNext()) items.add(iterator.next());
        return items;
    }

    private static GameSession sessionWithLockedHoard(LockedChest locked) {
        GameSession session = GameSession.start("Tester");
        Room room = session.getContext().getCurrentRoom();
        room.getMonsters().clear();
        room.getFloorItems().clear();
        room.addItem(locked);
        session.getContext().syncState();
        return session;
    }

    private static boolean carries(GameSession session, String name) {
        return session.getPlayer().findItem(name) != null;
    }

    @Test
    void aLockedChestAnswersLikeAnItemAndShowsNothingInside() {
        Chest real = hoard();
        LockedChest locked = new LockedChest(real, "k1");

        assertTrue(locked.isLocked());
        assertEquals(real.getName(), locked.getName());
        assertEquals(real.getWeight(), locked.getWeight(), 1e-9, "a lock does not make a chest lighter");
        assertFalse(locked.children().hasNext());
        assertFalse(locked.isContainer());
        assertEquals(0, locked.getValue(), "you cannot appraise what you cannot see");
    }

    @Test
    void onlyTheKeyThatFitsOpensIt() {
        Chest real = hoard();
        LockedChest locked = new LockedChest(real, "k1");

        assertFalse(locked.unlock(new Key("Wrong Key", "k2")));
        assertFalse(locked.unlock(null));
        assertTrue(locked.isLocked());

        assertTrue(locked.unlock(new Key("Right Key", "k1")));
        assertFalse(locked.isLocked());
        assertEquals(drain(real.children()), drain(locked.children()));
        assertEquals(real.getValue(), locked.getValue());
        assertTrue(locked.isContainer());
    }

    @Test
    void theRoomWalkCannotSeePastTheLockAndWasNotChangedToAchieveThat() throws Exception {
        Room room = new Room("T");
        LockedChest locked = new LockedChest(hoard(), "k1");
        room.addItem(locked);

        assertEquals(List.of(locked), drain(room.contents()));

        locked.unlock(new Key("Right Key", "k1"));
        assertEquals(3, drain(room.contents()).size(), "the chest and the two things in it");
        assertEquals(0, countOf(source("core/CompositeIterator.java"), "LockedChest"));
        assertEquals(0, countOf(source("commands/TakeCommand.java"), "LockedChest"));
    }

    @Test
    void takeCannotReachInsideUntilTheChestIsUnlocked() {
        GameSession session = sessionWithLockedHoard(new LockedChest(hoard(), "k1"));

        session.runLine("take test gem");
        assertFalse(carries(session, "Test Gem"));

        session.getPlayer().addItem(new Key("Right Key", "k1"));
        session.runLine("unlock");
        session.runLine("take test gem");

        assertTrue(carries(session, "Test Gem"));
    }

    @Test
    void unlockNeedsAKeyThatFits() {
        LockedChest locked = new LockedChest(hoard(), "k1");
        GameSession session = sessionWithLockedHoard(locked);

        session.runLine("unlock");
        assertTrue(locked.isLocked(), "no key at all");

        session.getPlayer().addItem(new Key("Wrong Key", "k2"));
        session.runLine("unlock test hoard");

        assertTrue(locked.isLocked(), "a key, but not this lock's");
    }

    @Test
    void undoRelocksTheChestAndPutsBackWhatWasTakenFromIt() {
        LockedChest locked = new LockedChest(hoard(), "k1");
        GameSession session = sessionWithLockedHoard(locked);
        session.getPlayer().addItem(new Key("Right Key", "k1"));

        session.runLine("unlock");
        session.runLine("take test gem");
        assertEquals(1, drain(locked.children()).size());

        session.runLine("undo");
        assertFalse(carries(session, "Test Gem"));
        assertEquals(2, drain(locked.children()).size(),
                "undoing the take refills the chest behind the proxy");

        session.runLine("undo");
        assertTrue(locked.isLocked(), "undoing the unlock shuts it again");
    }

    @Test
    void lookListsTheContentsOnlyOnceTheChestIsOpen() {
        GameSession session = sessionWithLockedHoard(new LockedChest(hoard(), "k1"));

        int mark = session.transcript().size();
        session.runLine("look");
        assertFalse(String.join("\n", session.transcript().subList(mark, session.transcript().size()))
                .contains("Test Crown"));

        session.getPlayer().addItem(new Key("Right Key", "k1"));
        session.runLine("unlock");

        mark = session.transcript().size();
        session.runLine("look");
        assertTrue(String.join("\n", session.transcript().subList(mark, session.transcript().size()))
                .contains("Test Crown"));
    }

    @Test
    void theProxyNeverHandsOutTheRealChest() {
        for (java.lang.reflect.Method method : LockedChest.class.getDeclaredMethods()) {
            if (!java.lang.reflect.Modifier.isPublic(method.getModifiers())) continue;
            assertNotEquals(Chest.class, method.getReturnType(),
                    method.getName() + " would be a hole in the lock");
            assertFalse(java.util.Collection.class.isAssignableFrom(method.getReturnType()),
                    method.getName() + " hands out the contents as a list");
        }

        for (java.lang.reflect.Field field : LockedChest.class.getDeclaredFields()) {
            assertTrue(java.lang.reflect.Modifier.isPrivate(field.getModifiers()), field.getName());
        }
    }

    @Test
    void everyDungeonLocksItsHoardAndLeavesTheKeyAtTheEntranceOfTheSameLevel() {
        for (long seed : new long[] {1L, 7L, 42L, 20260818L}) {
            RandomSource.getInstance().reseed(seed);
            GameSession session = GameSession.start("Tester");

            List<dungeonforge.core.DungeonLevel> levels = session.getWorld().getLevels();
            List<Room> rooms = levels.get(levels.size() - 1).getRooms();

            LockedChest locked = null;
            for (Room room : rooms) {
                for (Item item : room.getFloorItems()) {
                    if (item instanceof LockedChest chest) {
                        locked = chest;
                    }
                }
            }
            assertNotNull(locked, "seed " + seed + ": the last level has a locked hoard");
            assertTrue(locked.isLocked());

            Key key = null;
            for (Item item : rooms.get(0).getFloorItems()) {
                if (item instanceof Key foundKey) {
                    key = foundKey;
                }
            }
            assertNotNull(key, "seed " + seed + ": the key lies in the first room");
            assertTrue(locked.unlock(key), "the entrance key opens the hoard");

            for (int depth = 0; depth < levels.size() - 1; depth++) {
                for (Room room : levels.get(depth).getRooms()) {
                    for (Item item : room.getFloorItems()) {
                        assertFalse(item instanceof LockedChest);
                        assertFalse(item instanceof Key);
                    }
                }
            }
        }
    }

    @Test
    void exactlyThreeFilesOutsideTheProxyKnowItExists() throws Exception {
        List<String> filesThatKnow = new ArrayList<>();

        try (java.util.stream.Stream<java.nio.file.Path> files =
                     java.nio.file.Files.walk(java.nio.file.Path.of("src/main/java/dungeonforge"))) {
            for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".java") || name.equals("LockedChest.java")) {
                    continue;
                }
                if (codeOnly(java.nio.file.Files.readString(file)).contains("LockedChest")) {
                    filesThatKnow.add(name);
                }
            }
        }
        java.util.Collections.sort(filesThatKnow);
        assertEquals(List.of("BossRoomPopulator.java", "TurnSnapshot.java", "UnlockCommand.java"), filesThatKnow);
    }
}
