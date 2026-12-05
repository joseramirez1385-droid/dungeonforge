# Week 14 Evidence — Pipeline and Proxy

**Rule of the sheet:** every number goes next to the command that produced it. A number without
its command earns half marks. Run everything from the project root after `mvn -q compile`.

Two helpers used throughout. Paste them into your shell once:

```bash
ALL()  { find src/main/java -name '*.java' -exec python3 scripts/codeonly.py {} \; ; }
WALK() { java -cp target/classes dungeonforge.Main < scripts/walkthrough14.txt 2>/dev/null; }
```

`ALL` prints every production file with comments stripped. `WALK` plays a fixed 113-command game
on the default seed: it explores every level, picks up armor and potions, tries to wear the
armor, fights its way to the boss room and tries to open the hoard.

---

## 0. The Sprint 10 carry-over (US-10.4) — on the starter, before any code

```bash
ALL | grep -c 'of(EventType.LEVEL_ENTERED'     # publishers
ALL | grep -c 'case LEVEL_ENTERED'             # consumers
ALL | grep -c 'of(EventType.DELVE_SURVIVED'    # publishers
ALL | grep -c 'case DELVE_SURVIVED'            # consumers
python3 scripts/codeonly.py src/main/java/dungeonforge/core/GameWorld.java | grep -c 'populatorFor('
WALK | grep -c 'Deep Delver'
jshell --class-path target/classes scripts/heavytake.jsh 2>/dev/null
```

**0.1** Write the six numbers and the `heavytake` line.

> ✍️ 0, 2, 0, 2, 1, 0 floor 1 -> 0   carried false

**0.2** The walkthrough reaches level 4. Why does it never print "Deep Delver"?

> `AchievementSystem` unlocks it inside `case LEVEL_ENTERED`, and nothing publishes that event: two consumers, zero 
> publishers. The code that awards it has never run.

**0.3** `populatorFor(` appears once in `GameWorld`. Is that one a call or a declaration, and what
does that tell you?

> The declaration. One occurrence that is the declaration means zero callers: dead code, left behind when 
> `LevelGenerator` took over the choice in Week 10.

**0.4** `heavytake` puts a 99kg anvil on the floor and types `take anvil`. Your pack holds 60kg.
Where is the anvil afterwards? Open `TakeCommand.doExecute` and name the two lines that are in
the wrong order.

> Nowhere. The floor went from 1 item to 0, and the player is not carrying it. `it.remove()` runs inside the search 
> loop, before `player().canCarry(found)` can refuse the pickup.

**0.5** After US-10.4, run everything again and write the results. Which number did not move,
and why is that acceptable this sprint?

> 1, 2, 0, 2, 0, 2, floor 1 -> 1   carried false
> After US-10.4, `LEVEL_ENTERED` has 1 publisher and 2 consumers. `DELVE_SURVIVED` still has 0 publishers and 2 
> consumers because the win condition is planned for a later week. `populatorFor(` has 0 matches in `GameWorld.java`. 
> The heavy-item check printed `floor 1 -> 1 carried false`, so the anvil stayed on the floor.

My walkthrough printed 0 lines containing `Deep Delver` because it ended on Level 2. The `reachingLevelThreeUnlocksTheAchievementThatWasUnreachable` test passed, confirming that Deep Delver unlocks when the player reaches Level 3.

---

## 1. BEFORE the pipeline — where is damage decided? (starter or end of US-10.4)

```bash
C=src/main/java/dungeonforge/core/Combat.java
python3 scripts/codeonly.py $C | grep -c 'takeDamage('
python3 scripts/codeonly.py $C | grep -c 'damageFrom'
python3 scripts/codeonly.py $C | grep -c '0\.8'
WALK > /tmp/before-11.1.txt
grep -c 'you for' /tmp/before-11.1.txt                                        # blows landed on you
grep -o 'you for [0-9]*' /tmp/before-11.1.txt | awk '{s+=$3} END{print s}'    # total damage
grep -c 'You die in the dark' /tmp/before-11.1.txt
```

**1.1** Write the six numbers.

> On my US-10.4 project, the six baseline counts were `3, 3, 1, 8, 37, 0`. I ran the same walkthrough against a clean 
> copy of the Week 14 starter and reproduced the instructor’s walkthrough counts: `30, 247, 2`.

**1.2** Open `Combat.monsterActs`. A melee blow and a ranged blow are computed in two different
`case` arms. List every rule about damage you can find in `Combat`, and say which arm applies it.

> 1. The monster’s state multiplier is applied in `damageFrom()`. Both melee and ranged attacks use it.
2. `damageFrom()` rounds the result and uses `Math.max(1, ...)` to set a minimum of 1 damage. Both attack cases use this result.
3. The ranged attack case multiplies the result by `0.8` and rounds it again. This only applies to ranged attacks.
4. The ranged attack case uses `Math.max(1, ...)` a second time to keep the final ranged damage at 1 or higher.

The four rules are spread across two switch cases and one helper method. Their order comes from how the calculations are nested.

**1.3** If you had to add "defense reduces damage" today, how many places in `Combat` would you
edit?

> ✍️ I would edit two places to subtract defense after each attack’s damage modifiers: the melee case and the ranged 
> case. I could edit just `damageFrom()`, but then ranged attacks would apply the `0.8` multiplier after subtracting
> defense. Where I put the calculation determines the order.

---

## 2. BEFORE — the number on the status line (starter or end of US-11.1)

```bash
ALL | grep 'getDefense()' | grep -vc 'public int getDefense'    # who reads defense
ALL | grep -c 'instanceof Armor'                                # who knows what armor is
grep -c 'cannot equip' /tmp/before-11.1.txt                     # armor the walkthrough tried to wear
grep 'DEF' /tmp/before-11.1.txt | tail -1
```

**2.1** Write the three numbers and paste the status line.

> 0, 0, 1
Delver  HP 63/80  ATK 15  DEF 3  Gold 238  XP 119  Carry 6.7/60.0kg  wielding Notched Shortsword [dmg 5] (2.5kg, 25g)

**2.2** The status line says `DEF 3`. What has that 3 done for the player in eleven weeks?
Answer with a number from 2.1.

> `DEF 3` did nothing to reduce damage. The first count was `0`, meaning no code called `getDefense()`. The defense 
> value was loaded from `config.json`, stored in `Entity`, and displayed on the status line.

**2.3** Every theme kit creates an `Armor`. What can a player do with one?

> The player could carry armor and see its gold value. The `equip` command rejected it because it only handled weapons.
> My walkthrough printed `cannot equip` once.

---

## 3. BEFORE — the sword you can put down and keep swinging (starter or end of US-11.1)

```bash
printf 'equip sword\ndrop sword\nstatus\nquit\n' | java -cp target/classes dungeonforge.Main 2>/dev/null | grep -c 'wielding'
```

**3.1** Write the number. What should it be?

> 2, it should be 0: the sword is on the floor.

**3.2** Which command forgot something, and what?

> `DropCommand` forgot to unequip the weapon when it removed it from the player's inventory. `Player.equippedWeapon` 
> still pointed to the sword on the floor, so the game continued to show the player wielding it.

---

## 4. AFTER US-11.1 — the receipt for "nothing changed"

```bash
python3 scripts/codeonly.py $C | grep -c 'takeDamage('
python3 scripts/codeonly.py $C | grep -c 'damageFrom'
python3 scripts/codeonly.py $C | grep -c '0\.8'
WALK > /tmp/after-11.1.txt
diff /tmp/before-11.1.txt /tmp/after-11.1.txt | wc -l
ls src/main/java/dungeonforge/damage | wc -l
mvn -q test; grep -h 'Tests run:' target/surefire-reports/*.txt | awk -F'[:,]' '{s+=$2} END{print s}'
```

(If your `/tmp/before-11.1.txt` was taken on the *starter*, re-take it at your US-10.4 commit:
US-10.4 adds three `== Level` lines, and those are not this story's doing.)

**4.1** Write the seven numbers.

> 2, 0, 0, 0, 6, 196

**4.2** `diff` printed 0 lines over a 419-line transcript with 30 blows in it. What does that
prove, and what does it not prove?

> The diff printed 0 lines, so my before and after walkthroughs matched exactly. That shows the pipeline preserved the 
> results for the 8 blows in my run. Other combinations of attack power, monster state, and attack type are checked
> separately by the 240-case pipeline test.

**4.3** Six new files and `Combat` got one line shorter. Was that a good trade *so far*?
Be honest; §5 will change your answer.

> For Part A alone, six new files are a lot for a refactor that produces the same result. The payoff comes in Part B, 
> where I can add defense as a new step and register it in the pipeline without editing Combat.

---

## 5. AFTER US-11.2 — one class and one line

Do this in order. After T3 (the step is registered) and **before** you edit any test:

```bash
mvn -q test 2>&1 | grep -c 'ERROR\]   '      # failing tests
```

Then finish the story and run:

```bash
git diff --stat <your-US-11.1-sha> -- src/main/java/dungeonforge/core/Combat.java | wc -l
python3 scripts/codeonly.py src/main/java/dungeonforge/damage/DamagePipeline.java | grep -c 'new DefenseStep()'
WALK > /tmp/after-11.2.txt
grep -c 'you for' /tmp/after-11.2.txt
grep -o 'you for [0-9]*' /tmp/after-11.2.txt | awk '{s+=$3} END{print s}'
grep -c 'You die in the dark' /tmp/after-11.2.txt
grep -c 'cannot equip' /tmp/after-11.2.txt
grep 'DEF' /tmp/after-11.2.txt | tail -1
printf 'equip sword\ndrop sword\nstatus\nquit\n' | java -cp target/classes dungeonforge.Main 2>/dev/null | grep -c 'wielding'
```

**5.1** How many tests failed the moment defense started working? Name them.

> 1: theStandardPipelineListsItsRulesInOrder.

**5.2** Every monster blow in the game just got 3 points weaker and 195 of 196 tests did not
notice. Is that good news or bad news?

>  Both. The isolated tests still passed because they built their own three-step pipeline to check the original rules. 
> The gap was that the old suite did not check how much damage the player took in a normal fight using the standard
> pipeline.

**5.3** Write the eight numbers from the second block and paste the status line.

>
> 0,
1,
8,
9,
0,
0,
Delver  HP 77/80  ATK 15  DEF 6  Gold 238  XP 119  Carry 6.7/60.0kg  wielding Notched Shortsword [dmg 5] (2.5kg, 25g) 
> wearing Grave Shroud,
0

**5.4** Same 113 commands. Before: 30 blows, 247 damage, dead in the boss room. After: 33 blows,
59 damage, alive. Why are there *more* blows?

> the player died partway through the boss fight before defense was added. With defense and armor reducing each hit,
> the player survived long enough for three more blows to land, even though the total damage went down.

**5.5** `git diff --stat` on `Combat.java` printed nothing. Finish this sentence with numbers:
"Adding the defense rule cost ___ new class(es) and ___ changed line(s) in the pipeline, and ___
line(s) in `Combat`."

>Adding the defense rule cost 1 new class, 1 added line in `DamagePipeline.standard()`, and 0 changed lines in 
> `Combat.java`.

**5.6** 33 blows cost 59 points, under 2 a blow, with `DEF 12`. Which step is doing most of the
work now, and is that a pattern problem or a numbers problem?

> `MinimumDamageStep` is doing most of the work in the professor’s run. Defense reduces many hits below 1, and the 
> minimum step brings them back up to 1. That is a gameplay balance issue with the attack and defense values.

---

## 6. BEFORE the proxy — who looks inside a chest? (end of US-11.2)

```bash
find src/main/java -name '*.java' ! -name Chest.java ! -name Item.java \
  -exec python3 scripts/codeonly.py {} \; | grep -c '\.children()\|\.getContents()'
ALL | grep -c 'instanceof Chest'
jshell --class-path target/classes scripts/worldcount.jsh 2>/dev/null
```

**6.1** Write the two counts and the `worldcount` line.

> 5,
3,
loot 35  monsters 26  boss-room getChests 1

**6.2** Five call sites read a chest's contents. Name the files they are in.

> The five calls are in three files. `CompositeIterator.java` calls `children()` once to walk through items. 
> `TurnSnapshot.java` calls `getContents()` three times: once to save the contents and twice to restore them. 
> `CommandParser.java` calls `children()` once to show chest contents when the player uses `look`.

**6.3** Prediction, before you code: three places ask `instanceof Chest`. A `LockedChest` will
*not* be a `Chest`. What will each of those three places do when it meets one?

> 1. `Room.java` leaves it out of `getChests()` because the proxy implements `Item` and does not extend `Chest`.
>2. `TurnSnapshot.java` skips it when saving chest contents, so the existing undo logic cannot restore its lock state or contents.
>3. `CommandParser.java` treats it as an ordinary floor item in `look`. The separate chest display misses it 
because `getChests()` leaves it out.

---

## 7. AFTER US-11.3 — the receipt, and the blind spots

```bash
for f in core/CompositeIterator commands/TakeCommand core/Room; do
  git diff --stat <your-US-11.2-sha> -- src/main/java/dungeonforge/$f.java | wc -l; done
for f in $(find src/main/java -name '*.java' ! -name LockedChest.java); do
  python3 scripts/codeonly.py $f | grep -q LockedChest && basename $f; done | sort
jshell --class-path target/classes scripts/worldcount.jsh 2>/dev/null
WALK | grep -n "Tyrant's"
find src/main/java -name '*.java' | wc -l
bash scripts/verify_wk14.sh | tail -1
```

**7.1** Write the three diff counts and the list of files.

> ✍️ _your answer_

**7.2** `take` cannot reach inside a locked hoard and `TakeCommand.java` did not change. Explain
how, naming the one method that makes it true.

> ✍️ _your answer_

**7.3** Paste the `worldcount` line. Loot went from 35 to ___ and monsters from 26 to ___.
Account for the loot change item by item, and say what the monster number proves.

> ✍️ _your answer_

**7.4** `boss-room getChests` went from 1 to 0, and the hoard is still on the floor. Was your
6.3 prediction right? Is this a bug today?

> ✍️ _your answer_

**7.5** Paste the `WALK | grep` output. Which line shows protection and which shows the proxy
getting out of the way?

> ✍️ _your answer_

**7.6** The "locked" line says `11.5kg`. An empty chest weighs 5.0kg. What did the proxy just tell a
player who has not found the key, and is that a defect?

> ✍️ _your answer_

**7.7** File count and harness line.

> ✍️ _your answer_

---

## 8. The honest accounting

**8.1 Pipeline.** One thing it bought, with a number from §5. One thing it cost, with a number
from §4.

> ✍️ _your answer_

**8.2 Proxy.** One thing it bought, with a number from §7. One thing it cost, with a number
from §7.

> ✍️ _your answer_

**8.3** Hours per story, actual:

| Story | Points | Hours |
|---|---|---|
| US-10.4 | 1 | |
| US-11.1 | 3 | |
| US-11.2 | 3 | |
| US-11.3 | 3 | |

**8.4 Retro line.** One sentence: what will you do differently in Sprint 12?

> ✍️ _your answer_
