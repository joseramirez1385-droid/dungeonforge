package dungeonforge;

import dungeonforge.config.GameConfig;
import dungeonforge.config.RandomSource;
import dungeonforge.core.Player;
import dungeonforge.events.DamageMeter;
import dungeonforge.events.EventBus;
import dungeonforge.events.EventType;
import dungeonforge.events.GameEvent;
import dungeonforge.items.BasicWeapon;
import dungeonforge.items.EnchantmentRegistry;
import dungeonforge.items.Weapon;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class CarryOverTest {

    @BeforeEach
    void setUp() {
        GameConfig.resetForTests();
        RandomSource.resetForTests();
    }

    // ===================== US-8.5: the carry-over =====================

    @Test
    void enchantmentNamesAreCaseAndWhitespaceInsensitive() {
        assertTrue(EnchantmentRegistry.isKnown("FLAMING"), "a player typing in caps is not an error");
        assertTrue(EnchantmentRegistry.isKnown("  frost  "));
        assertTrue(EnchantmentRegistry.isKnown("Vampiric"), "nor is ordinary capitalisation");
        Weapon w = EnchantmentRegistry.apply("  FLAMING ", new BasicWeapon("Iron Sword", 3.0, 40, 8));
        assertEquals("Flaming Iron Sword", w.getName());
        assertFalse(EnchantmentRegistry.isKnown("sparkly"), "unknown is still unknown");
    }

    @Test
    void theMonsterStateEventIsSpelledCorrectly() {
        assertNotNull(EventType.valueOf("MONSTER_STATE_CHANGED"));
        for (EventType t : EventType.values()) {
            assertFalse(t.name().contains("SATE"), "left-over typo: " + t.name());
        }
    }
// ===================== US-9.4: carried from Sprint 9 =====================

    @Test
    void theDamageWarningTracksThePlayersOwnMaximumNotTheStartingValue() {
        Player p = new Player("Tester");
        EventBus bus = new EventBus();
        List<String> heard = new ArrayList<>();
        bus.subscribe(e -> {if (e.getType() == EventType.MESSAGE) heard.add(String.valueOf(e.get("text")));});
        bus.subscribe(new DamageMeter(bus, p, 0.25));

        int originalMax = p.getMaxHp(); // 80 with the default config
        p.setMaxHp(originalMax * 2);    // 160

        int between = (int) Math.round(0.25 * originalMax) + 10;

        p.setHp((int) Math.round(0.25 * p.getMaxHp()) + 10);
        bus.publish(GameEvent.of(EventType.DAMAGE_TAKEN, "amount", 1));
        assertTrue(heard.stream().noneMatch(s -> s.contains("DANGER")), "50 of 160 is not nearly dead");

        p.setHp(between);
        bus.publish(GameEvent.of(EventType.DAMAGE_TAKEN, "amount", 1));
        assertTrue(heard.stream().anyMatch(s -> s.contains("DANGER")),
                "30 of 160 is below a quarter, so the warning must fire");
    }
    // US-10.4 carry-over

    private static List<GameEvent> record(dungeonforge.session.GameSession session, EventType type) {
        List<GameEvent> seen = new ArrayList<>();
        session.getBus().subscribe(event -> {if (event.getType() == type) seen.add(event); });
        return seen;
    }

    private static void standAtStairs(dungeonforge.session.GameSession session, int levelIndex) {
        List<dungeonforge.core.Room> rooms = session.getWorld().getLevels().get(levelIndex).getRooms();
        dungeonforge.core.Room last = rooms.get(rooms.size() - 1);
        last.getMonsters().clear();
        session.getContext().setCurrentRoom(last);
        session.getContext().syncState();
    }

    @Test
    void goingDownAStaircasePublishesLevelEnteredWithTheNewDepthAndTheme() {
        for (long seed : new long[] {1L, 7L, 20260818L}) {
            RandomSource.getInstance().reseed(seed);
            dungeonforge.session.GameSession session = dungeonforge.session.GameSession.start("Tester");
            List<GameEvent> seen = record(session, EventType.LEVEL_ENTERED);
            standAtStairs(session, 0);
            session.runLine("down");
            assertEquals(1, seen.size(), "Seed " + seed + ": one staircase, one event");
            assertEquals(2, seen.get(0).getInt("depth"));
            assertEquals(session.getWorld().getLevels().get(1).getThemeName(), seen.get(0).getString("theme"));
        }
    }

    @Test
    void movingWithinALevelPublishesNoLevelEntered() {
        dungeonforge.session.GameSession session = dungeonforge.session.GameSession.start("Tester");
        List<GameEvent> seen = record(session, EventType.LEVEL_ENTERED);
        String direction = session.getContext().getCurrentRoom().getExits().keySet().iterator().next();
        session.runLine(direction);
        assertEquals(0, seen.size(), "A doorway stays on the same level");
    }

    @Test
    void reachingLevelThreeUnlocksTheAchievementThatWasUnreachable() {
        dungeonforge.session.GameSession session = dungeonforge.session.GameSession.start("Tester");
        standAtStairs(session, 0);
        session.runLine("down");
        session.runLine("quests");
        assertFalse(String.join("\n", session.transcript()).contains("Deep Delver"),
                "Level 2 is too early for Deep Delver");
        standAtStairs(session, 1);
        session.runLine("down");
        assertTrue(String.join("\n", session.transcript()).contains("Deep Delver"),
                "Reaching level 3 unlocks Deep Delver");
    }

    @Test
    void anItemTooHeavyToTakeStaysWhereItWas() {
        dungeonforge.session.GameSession session = dungeonforge.session.GameSession.start("Tester");
        dungeonforge.core.Room room = session.getContext().getCurrentRoom();
        dungeonforge.items.Armor anvil =
                new dungeonforge.items.Armor("Test Anvil", 99.0, 5, 1);
        dungeonforge.items.Chest crate = new dungeonforge.items.Chest("Test Crate");
        dungeonforge.items.Armor ingot =
                new dungeonforge.items.Armor("Test Ingot", 99.0, 5, 1);
        crate.add(ingot);
        room.addItem(anvil);
        room.addItem(crate);
        session.runLine("take test anvil");
        assertNull(session.getPlayer().findItem("test anvil"));
        assertTrue(room.getFloorItems().contains(anvil), "The anvil should stay on the floor");
        session.runLine("take test ingot");
        assertNull(session.getPlayer().findItem("test ingot"));
        assertTrue(crate.getContents().contains(ingot), "The ingot should stay in the chest");
    }

    @Test
    void gameWorldNoLongerCarriesTheDeadCopyOfPopulatorFor() {
        for (java.lang.reflect.Method method : dungeonforge.core.GameWorld.class.getDeclaredMethods()) {
            assertNotEquals("populatorFor", method.getName(),
                    "LevelGenerator owns the populator choice");
        }
    }
}

