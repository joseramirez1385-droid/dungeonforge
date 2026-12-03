# Sprint 11 Plan — Week 14 — Pipeline and Proxy — SUPPLIED

**Epics:** E14, Damage rules · E15, Guarded things · **Patterns:** Pipeline (the Chain of
Responsibility family) and Proxy (Head First Ch. 11; Chain of Responsibility is in the appendix)

> **Stories, acceptance criteria and sub-tasks are supplied.** Each sub-task is tagged `[AC3]`
> for the criterion it serves, and **each one names the file it belongs in.**
>
> **This sprint opens with a carry-over, US-10.4.** Nothing was planted. Two listeners have been
> waiting since Week 5 for an event that no line of code has ever sent, and Sprint 10's `take`
> destroys an item it refuses to pick up.

## Sprint Goal

> What a monster's blow costs is decided in one list you can read from top to bottom, and the
> boss's hoard is behind a lock that no command had to be taught about.

## Capacity

| Sprint | Committed | Completed |
|---|---|---|
| Sprint 7 (Wk 9) | 11 | ____ |
| Sprint 8 (Wk 10) | 12 | ____ |
| Sprint 9 (Wk 12) | 10 | ____ |
| Sprint 10 (Wk 13) | 10 | ____ |
| **Sprint 11 (Wk 14)** | **11** | ____ |

**Eight sprints, eight empty Completed columns.** Two sprints are left after this one. Fill in
Sprint 10 from your commit timestamps before you start; Part E asks for actual hours per story.

## Committed stories

| Issue | Story | Points |
|---|---|---|
| **US-10.4** | **Carried over from Sprint 10** — two things Sprint 10 left behind | **2** |
| US-11.1 | One place decides what a blow is worth | 3 |
| US-11.2 | Defense and armor finally count | 3 |
| US-11.3 | The lock on the hoard | 3 |

**Capacity:** ~10 points · **Committed:** 11 points (9 new + **2 carried over**). One over. The
carry-over grew when a second Sprint 10 defect turned up; if you run short, US-11.3 is the story
that moves to Sprint 12.

## Suggested order

0. **US-10.4 first.** About an hour. One `if`, one line moved, one deletion.
1. **US-11.1** — the Pipeline. It ends with the game behaving *exactly* as it did, and that is
   the acceptance criterion. Read AC7.
2. **US-11.2** — one new step and one line to register it. This is the story where the game
   changes, and `Combat.java` does not.
3. **US-11.3** — the Proxy. Three files learn that a locked chest exists. Count them when you
   finish.

> **Measure first.** Fill in `docs/evidence.week14.md` §0–§3 on the starter *before* you write
> any code. A number without the command that produced it earns half marks.
>
> **Greps.** Every counting command pipes through `scripts/codeonly.py`. Comments in this week's
> reference mention `damageFrom`, `getDefense` and `getSubject()` by name. Count code.

---

# US-10.4 — Two things Sprint 10 left behind · 2 pts · CARRIED OVER FROM SPRINT 10

**As a** player, **I want** the game to notice when I reach a new level, **so that** the
"Deep Delver" achievement that has been in the code since Week 5 can actually be earned.

**As a** player, **I want** an item that is too heavy for me to stay where it is,
**so that** being refused does not destroy it.

**Background you can verify.** `AchievementSystem` and `CombatLog` each have a
`case LEVEL_ENTERED`, and nothing publishes that event. Sprint 10's `TakeCommand` removes the
item from the room *before* it checks the weight, so a refused item is in neither place.
`GameWorld` still carries a private `populatorFor` that nothing calls.

### Acceptance criteria

| # | Criterion |
|---|---|
| AC1 | Going down a staircase publishes exactly one `LEVEL_ENTERED` event carrying `depth` (the new level's depth, an int) and `theme` (the new level's theme name). |
| AC2 | Moving between two rooms on the same level publishes no `LEVEL_ENTERED`. |
| AC3 | Reaching depth 3 unlocks "Deep Delver". `AchievementSystem.java` is not edited. |
| AC4 | `take` on an item the player cannot carry leaves the item exactly where it was, on the floor or inside its chest, and the player without it. |
| AC5 | `GameWorld` no longer declares `populatorFor`, and the five imports only it used are gone. |
| AC6 | Five new tests in `CarryOverTest.java`; the suite is 188/188. |

### Sub-tasks

| # | Sub-task | File |
|---|---|---|
| T1 | `[AC1][AC4][AC5]` Run evidence §0 on the starter and record the numbers. | `docs/evidence.week14.md` |
| T2 | `[AC1][AC2]` In `doExecute()`, find the level of the room you are leaving and the level of the room you arrive in (`ctx.getWorld().levelContaining(...)`). If the depths differ, publish `GameEvent.of(EventType.LEVEL_ENTERED, "depth", …, "theme", …)`. | `commands/MoveCommand.java` |
| T3 | `[AC3]` No code. Run the test and confirm `git diff --stat -- src/main/java/dungeonforge/events/AchievementSystem.java` prints nothing. | — |
| T4 | `[AC4]` Declare the iterator before the loop so it outlives it. Inside the loop, only remember the match and `break`; do **not** call `it.remove()` there. Call `it.remove()` after the `canCarry` check, on the line before `player().addItem(found)`. | `commands/TakeCommand.java` |
| T5 | `[AC5]` Delete `populatorFor` and its javadoc, then delete the imports the compiler now reports as unused (`RandomSource`, `BossRoomPopulator`, `RoomPopulator`, `StandardRoomPopulator`, `TreasureRoomPopulator`). | `core/GameWorld.java` |
| T6 | `[AC6]` Add the five tests under a `US-10.4` heading. | `CarryOverTest.java` |

**Not in this story.** `DELVE_SURVIVED` has two consumers and no publisher too. It needs a way to
*win*, and the game does not have one yet. That is Week 15. Leave it, and say so in §0.

---

# US-11.1 — One place decides what a blow is worth · 3 pts

**As a** developer, **I want** every rule about monster damage to be one small class in one
ordered list, **so that** adding a rule next story does not mean editing `Combat`.

**This story changes no behaviour.** That is AC7, and it is the hard one.

### Acceptance criteria

| # | Criterion |
|---|---|
| AC1 | `damage/Hit` is a record of `(Monster attacker, Player defender, Action.Type kind)` with `isRanged()`. |
| AC2 | `damage/DamageStep` is an interface with `int apply(Hit hit, int amount)` and a default `name()` that returns the simple class name. |
| AC3 | `damage/DamagePipeline` has `then(step)` (returns the pipeline; throws `IllegalArgumentException` on null), `resolve(hit)` (starts from the attacker's attack power and applies every step in order), `trace(hit)` (an `int[]` of length `size() + 1`: the amount before any step and after each), `stepNames()` and `size()`. |
| AC4 | Three steps exist: `StateMultiplierStep`, `RangedPenaltyStep` (with `RANGED_FACTOR = 0.8`) and `MinimumDamageStep`. `DamagePipeline.standard()` returns them in that order. |
| AC5 | `Combat` has `Combat(EventBus)` (uses `standard()`) and `Combat(EventBus, DamagePipeline)`. For both `ATTACK` and `RANGED_ATTACK` it deals exactly what the pipeline returns and reports that number in `DAMAGE_TAKEN`. |
| AC6 | **The deletion.** `Combat.java`, comments stripped, contains 0 × `damageFrom`, 0 × `0.8`, 0 × `damageMultiplier`, and exactly 1 × `player.takeDamage(`. |
| AC7 | **No behaviour change.** `scripts/walkthrough14.txt` produces a transcript identical to the one from the end of US-10.4 (`diff` prints 0 lines), and the 240-case comparison test passes. |
| AC8 | Eight new tests in `PipelineProxyTest.java`; the suite is 196/196. |

### Sub-tasks

| # | Sub-task | File |
|---|---|---|
| T1 | `[AC7]` **Before any code:** save the transcript. `java -cp target/classes dungeonforge.Main < scripts/walkthrough14.txt > /tmp/before-11.1.txt`. Record evidence §1. | `docs/evidence.week14.md` |
| T2 | `[AC1]` Write the record. | `damage/Hit.java` |
| T3 | `[AC2]` Write the interface. | `damage/DamageStep.java` |
| T4 | `[AC3]` Write the pipeline: a private `List<DamageStep>`, then the five methods. `trace` fills `out[0]` with the attack power and `out[i + 1]` with step `i` applied to `out[i]`. | `damage/DamagePipeline.java` |
| T5 | `[AC4]` `apply` returns `(int) Math.round(amount * hit.attacker().getState().damageMultiplier())`. | `damage/StateMultiplierStep.java` |
| T6 | `[AC4]` `apply` returns `(int) Math.round(amount * RANGED_FACTOR)` when `hit.isRanged()`, otherwise `amount`. | `damage/RangedPenaltyStep.java` |
| T7 | `[AC4]` `apply` returns `Math.max(1, amount)`. | `damage/MinimumDamageStep.java` |
| T8 | `[AC4]` Add `static DamagePipeline standard()` listing the three steps. | `damage/DamagePipeline.java` |
| T9 | `[AC5]` Add the `pipeline` field, the second constructor and `getPipeline()`. Make `Combat(EventBus)` call `this(bus, DamagePipeline.standard())`. | `core/Combat.java` |
| T10 | `[AC5][AC6]` In `monsterActs`, merge the `ATTACK` and `RANGED_ATTACK` arms into one `case ATTACK, RANGED_ATTACK ->` that calls `pipeline.resolve(new Hit(m, player, action.getType()))`. **Delete** `damageFrom`. | `core/Combat.java` |
| T11 | `[AC7]` Run the walkthrough again into `/tmp/after-11.1.txt` and `diff` the two files. Zero lines, or you are not done. | — |
| T12 | `[AC8]` Add the eight tests under a `US-11.1` heading. | `PipelineProxyTest.java` |

**Left on purpose.** At the end of this story the player's `DEF 3` still does nothing. No
criterion above asks you to fix it. US-11.2 owns it.

---

# US-11.2 — Defense and armor finally count · 3 pts

**As a** player, **I want** my defense and the armor I find to reduce the damage I take,
**so that** the `DEF` on my status line and the armor in every theme's loot table mean something.

### Acceptance criteria

| # | Criterion |
|---|---|
| AC1 | `damage/DefenseStep` returns `amount - hit.defender().getDefense()`. |
| AC2 | `DamagePipeline.standard()` is now, in order: `StateMultiplierStep`, `RangedPenaltyStep`, `DefenseStep`, `MinimumDamageStep`. |
| AC3 | `Player` has `wear(Armor)` (returns what was worn before, or null; `wear(null)` takes armor off), `getWornArmor()`, and `getDefense()` returning base defense plus the worn armor's. Armor replaces armor. `describe()` reports the total. |
| AC4 | `equip <armor>` wears the armor and leaves it in the inventory. `equip` still refuses an item that is neither weapon nor armor. |
| AC5 | `undo` after `equip <armor>` restores what was worn before. |
| AC6 | Dropping the wielded weapon or the worn armor un-readies it. `undo` of that drop readies it again. |
| AC7 | **The receipt.** `Combat.java` is byte-identical to the end of US-11.1, and `DamagePipeline.java` contains exactly one `new DefenseStep()`. |
| AC8 | Eight new tests; one US-11.1 test (`theStandardPipelineListsItsRulesInOrder`) changes its expected list. The suite is 204/204. |

### Sub-tasks

| # | Sub-task | File |
|---|---|---|
| T1 | `[AC1][AC4][AC6]` Record evidence §2 and §3 on the tree as it stands (defense readers, the armor you cannot wear, the sword you can drop and keep swinging). | `docs/evidence.week14.md` |
| T2 | `[AC1]` Write the step. One line of arithmetic. | `damage/DefenseStep.java` |
| T3 | `[AC2]` Add `.then(new DefenseStep())` between the ranged step and the minimum step. | `damage/DamagePipeline.java` |
| T4 | `[AC3]` Add the `wornArmor` field, `wear`, `getWornArmor`, override `getDefense()`. In `describe()` print `getDefense()` instead of the field and append the worn armor's name. | `core/Player.java` |
| T5 | `[AC4]` Before the `instanceof Weapon` check, add an `instanceof Armor` branch that calls `player().wear(a)` and returns true. | `commands/EquipCommand.java` |
| T6 | `[AC5]` Capture `player.getWornArmor()` in the constructor and call `player.wear(worn)` in `restore()`. | `commands/TurnSnapshot.java` |
| T7 | `[AC6]` After `removeItem`, un-ready the item if it is the equipped weapon (`unequip()`) or the worn armor (`wear(null)`). | `commands/DropCommand.java` |
| T8 | `[AC7]` Run `git diff --stat <US-11.1 sha> -- src/main/java/dungeonforge/core/Combat.java`. It prints nothing. | — |
| T9 | `[AC8]` Change the expected list in the one US-11.1 test; add the eight tests under a `US-11.2` heading. | `PipelineProxyTest.java` |

---

# US-11.3 — The lock on the hoard · 3 pts

**As a** player, **I want** the boss's hoard to be locked until I bring its key,
**so that** the last chest in the dungeon is earned.

**As a** developer, **I want** that lock to be an object standing in for the chest,
**so that** `take`, `look`, `loot` and the room walk do not each need an `if (locked)`.

### Acceptance criteria

| # | Criterion |
|---|---|
| AC1 | `items/Key` implements `Item` and has `opens()`, the id of the lock it fits. |
| AC2 | `items/LockedChest` implements `Item`, is built from `(Chest subject, String lockId)` and rejects a null subject. While locked: `children()` is empty, `isContainer()` is false, `getValue()` is 0. `getName()` and `getWeight()` are always the subject's. |
| AC3 | `unlock(Key)` opens the lock only when the key's `opens()` equals the lock id, and returns whether the chest is open. Once open, `children()` and `getValue()` are the subject's. |
| AC4 | `LockedChest` has no public method that returns a `Chest` or a `Collection`, and every field is private. |
| AC5 | `memento()` returns a `Runnable` that restores the lock state and the contents as they were when it was created. `TurnSnapshot` uses it: `undo` after a `take` from an open hoard refills it, and `undo` after `unlock` locks it again. |
| AC6 | `RoomPopulator` has a hook `present(Chest, int)` that returns the chest by default. `BossRoomPopulator` overrides it to return a `LockedChest` with lock id `HOARD_LOCK`. |
| AC7 | The entrance (`rooms.get(0)`) of the final level holds a `Key` that opens `HOARD_LOCK`. It is placed without a dice roll. No other level holds a `Key` or a `LockedChest`. |
| AC8 | `unlock [name]` is a registered command, allowed while Exploring. It tries each carried `Key` on the first locked chest on the floor whose name matches, and refuses when none fits. |
| AC9 | `look` lists the contents of an open `LockedChest` and lists nothing inside a locked one. |
| AC10 | **The receipt.** `CompositeIterator.java`, `TakeCommand.java` and `Room.java` are byte-identical to the end of US-11.2. Exactly three files other than `LockedChest.java` name it: `BossRoomPopulator`, `TurnSnapshot`, `UnlockCommand`. |
| AC11 | Ten new tests; the suite is 214/214. |

### Sub-tasks

| # | Sub-task | File |
|---|---|---|
| T1 | `[AC10]` Record evidence §6 before coding: how many call sites read a chest's contents today. | `docs/evidence.week14.md` |
| T2 | `[AC1]` A leaf item: name, `opens`, weight 0.1, value 0. | `items/Key.java` |
| T3 | `[AC2][AC3][AC4]` Fields `subject`, `lockId`, `locked = true`, all private. `children()` returns `Collections.emptyIterator()` while locked and `subject.children()` otherwise. Do not override `isContainer()`; the default asks `children()`. No getter for the subject. | `items/LockedChest.java` |
| T4 | `[AC5]` `memento()`: copy `locked` and `new ArrayList<>(subject.getContents())` into locals, return a lambda that writes both back. | `items/LockedChest.java` |
| T5 | `[AC5]` In the constructor's walk, `if (i instanceof LockedChest lc) lockMementos.add(lc.memento());`. In `restore()`, run every memento. | `commands/TurnSnapshot.java` |
| T6 | `[AC6]` Add `protected Item present(Chest chest, int depth) { return chest; }` and call it where `populate` adds the chest to the floor. | `factory/RoomPopulator.java` |
| T7 | `[AC6]` Add `public static final String HOARD_LOCK = "hoard";` and override `present`. | `factory/BossRoomPopulator.java` |
| T8 | `[AC7]` At the end of `populateRooms`: `if (isFinalLevel && rooms.size() > 1) rooms.get(0).addItem(new Key("Tyrant's Key", BossRoomPopulator.HOARD_LOCK));` | `generate/LevelGenerator.java` |
| T9 | `[AC8]` Extend `AbstractCommand`. Find the first `LockedChest` on `room().getFloorItems()` that is locked and matches `args`; try each `Key` in the inventory; return true only when one opens it. | `commands/UnlockCommand.java` |
| T10 | `[AC8]` `register("unlock", UnlockCommand::new);` | `commands/CommandParser.java` |
| T11 | `[AC8]` Add `"unlock"` to `VERBS`. | `states/ExploringState.java` |
| T12 | `[AC9]` In `describeRoom`, after the `On the floor:` line, list `i.children()` the way the chest loop below it does. | `commands/CommandParser.java` |
| T13 | `[AC10]` Run the three `git diff --stat` commands and the file count from evidence §7. | — |
| T14 | `[AC11]` Add the ten tests under a `US-11.3` heading. | `PipelineProxyTest.java` |

---

## Definition of Done for the sprint

- `mvn test` → 214/214.
- `bash scripts/verify_wk14.sh` → every line PASS.
- `docs/evidence.week14.md` complete, every number with its command.
- `docs/proxy-pipeline-clinic.md` complete.
- One commit per story at least, each message starting with the story id.
