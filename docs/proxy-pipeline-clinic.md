# The Pipeline / Proxy Clinic — Week 14, Part D

Four questions, 10 points. 🔨 means you change code, measure, and **put it back**
(`git checkout -- src`). 🔎 means you read code and count. Unmarked means you think.
Do this after US-11.3 is green. Every number needs its command.

```bash
WALK() { java -cp target/classes dungeonforge.Main < scripts/walkthrough14.txt 2>/dev/null; }
```

---

## D1 — Order is a rule · 3 pts 🔨

`DamagePipeline.standard()` lists four steps. Nothing in Java stops you listing them in another
order.

**D1.1** *Before you run anything.* An **enraged** monster (×1.5) with attack **10** hits a
player with **DEF 3** in melee. Write the five numbers `trace()` returns for the standard order.
Then write them for a pipeline where `DefenseStep` is moved to the **front**.

```
 Standard order: `[10, 15, 15, 12, 12]`.
Defense first: `[10, 7, 11, 11, 11]`.
In the standard order, the enraged multiplier turns 10 into 15 before defense subtracts 3. With defense first, the 
multiplier acts on 7, and `Math.round(7 × 1.5)` gives 11. The ranged step leaves the amount alone because this is a
melee attack.
```

**D1.2** Now move `.then(new DefenseStep())` to the front of `standard()` and run:

```bash
mvn -q test 2>&1 | grep 'ERROR\]   ' | sed 's/:[0-9].*//'
WALK | grep -c 'you for'
WALK | grep -o 'you for [0-9]*' | awk '{s+=$3} END{print s}'
WALK | grep 'DEF' | tail -1 | cut -c1-24
```

Paste the failing tests and the three results. Put the code back.

```
Two tests failed: `theStandardPipelineListsItsRulesInOrder` and `defenseComesOffAfterTheMultipliersAndBeforeTheFloor`. 
The first caught the change in step order. The second expected 15 after the first step but got 7 because defense subtracted 3 before the state multiplier ran.
With defense first, the walkthrough recorded 12 hits, 41 total damage, and the status excerpt `Delver  HP 46/80  ATK`. 
The standard order recorded 12 hits, 43 total damage, and `Delver  HP 44/80  ATK`.
Moving defense first changed the amount the attack multiplier used. The hit count stayed the same, but the player took 2 less damage in this run.
```

**D1.3** Which order is correct?

>multiplier → ranged penalty → defense → minimum damage.

**D1.4** In Week 13's `Combat`, where was this same decision made, and who made it?

> In Week 13, the programmer decided the order in `Combat.monsterActs()` and its `damageFrom()` helper. The helper
> applied the monster’s state multiplier, rounded the result, and enforced a minimum of 1. The ranged attack case then
> multiplied that result by 0.8, rounded it again, and enforced the minimum a second time. The order was built into the 
> method calls and nested calculations.

---

## D2 — Why the floor is last · 2 pts 🔨

**D2.1** Swap the last two lines of `standard()` so `MinimumDamageStep` runs **before**
`DefenseStep`. Run:

```bash
mvn -q test 2>&1 | grep -c 'ERROR\]   '
WALK | grep -c 'you for -'
WALK | grep 'you for -' | head -1
WALK | grep 'DEF' | tail -1 | cut -c1-24
```

Paste the four results. Put the code back.

```bash
4,
4,
Ghoul hits you for -5.
Delver  HP 47/80  ATK
```

**D2.2** The log says a Ghoul hit you for −5. Did you gain 5 HP? Find the line that answers that
and quote it.

```
No, I didn’t gain 5 HP. The log can say the Ghoul hit me for −5, but `Math.max(0, amount)` turns −5 into 0 before 
subtracting it. My HP stays the same.
`Entity.java`, line 42:
`public void takeDamage(int amount) { hp = Math.max(0, hp - Math.max(0, amount)); }`
```

**D2.3** `MinimumDamageStep` is an *invariant* ("a blow that lands costs at least 1"), not a
*modifier*. What in the code guarantees it stays last? Be exact.

>`MinimumDamageStep` has to run last because a landed hit should still cost at least 1 HP after all the other steps 
> finish. In our code, the last call in `DamagePipeline.standard()` is `.then(new MinimumDamageStep())`. The `then()` 
> method appends each step to the list, and `resolve()` runs the list in that order. That’s what puts the minimum last.

---

## D3 — Pipeline or Chain? · 2 pts

Head First's appendix describes **Chain of Responsibility**: each handler either deals with the
request or passes it to the next one. Our damage code is its cousin, a **pipeline**: every step
runs, and each one transforms the amount.

**D3.1** Fill in the table.

| | Classic chain | `DamagePipeline` |
|---|---|---|
| Who decides whether the next handler runs? | The current handler decides whether to handle the request or pass it along.| `DamagePipeline.resolve()` runs the next step in the list. |
| How many handlers act on one request? | Several handlers may check the request, but at most one handles it |Every registered step processes the hit. |
| What does a handler return? | The result of handling the request, or the result from passing it to the next handler.|  An `int` that becomes the damage amount for the next step.|

> ✍️ _your answer_

**D3.2** Read `CommandParser.parse()` (Week 7). It checks: blank input → unknown verb → verb not
allowed in this state → build the command. Which family is *that*, and what is your evidence?

> `CommandParser.parse()` is closer to the chain family because each check can stop the process early. In the code, 
> blank input, an unknown verb, and a verb that isn’t allowed in the current state each return `NoCommand` right away. 
> The parser only builds the requested command if it gets past all three checks.

**D3.3** Suppose `DefenseStep` were allowed to stop the pipeline when it reduced a blow to zero
or less. Name the rule that would silently stop holding.

> The rule that every landed hit costs at least 1 damage would stop holding. If `DefenseStep` stopped the pipeline at 
> zero or below, `MinimumDamageStep` would never run to bring the amount back up to 1.

---

## D4 — Three wrappers and one hole · 3 pts 🔎🔨

You have now written three classes that hold another object and stand in front of it.

**D4.1** 🔎 Fill in the table from the code, not from memory.

| | `WeaponDecorator` (Wk 9) | `LegacyBestiaryAdapter` (Wk 12) | `LockedChest` (Wk 14) |
|---|---|---|---|
| Same interface as what it wraps? | | | |
| What does it do to a call? | | | |
| Who creates it? | | | |
| Can you stack several? | | | |

> ✍️ _your answer_

**D4.2** A `boolean locked` field inside `Chest`, checked in `Chest.children()`, would also have
been exactly one `if`. Run this and then say what the proxy bought that the boolean would not,
and what the boolean would have spared you.

```bash
git diff --stat <starter-sha> -- src/main/java/dungeonforge/items/Chest.java | wc -l
find src/main/java -name '*.java' -exec python3 scripts/codeonly.py {} \; | grep -c 'instanceof Chest'
```

>`Chest.java` had 0 changes, and `LockedChest` appeared on 6 lines across 3 other source files. The proxy let me protect
> the boss hoard’s contents and value without changing how regular chests work. A boolean inside `Chest` would have 
> saved the extra wrapper class and kept the hoard visible to `getChests()`. It would still need checks on methods like 
> `getContents()` so callers couldn’t reach the locked loot directly.

**D4.3** 🔨 Add this to `LockedChest` and run the tests:

```java
public Chest getSubject() { return subject; }
```
```bash
mvn -q test 2>&1 | grep 'ERROR\]   ' | sed 's/:[0-9].*//'
```

Paste what fails. Then write the two lines of code a `TakeCommand` could now use to empty a locked
hoard. Put the code back.

> 1 test ran and 1 failed.
`PipelineProxyTest.theProxyNeverHandsOutTheRealChest:426 getSubject would be a hole in the lock ==> expected: not equal 
> but was: <class dungeonforge.items.Chest>`The test failed because adding `getSubject()` gave callers the real `Chest`.
> Once a caller has that chest, it can clear the contents while the hoard is still locked.

**D4.4** `TurnSnapshot` needed the contents to make undo work, and it was not given them. What
was it given instead, and why is that safer?

> `TurnSnapshot` got a `Runnable` from `memento()`. The proxy saved a copy of the contents and the lock state inside
> that callback. Undo can run it to restore the chest, while the chest itself and its contents list stay private.

---

## Turning it in

Commit `docs/proxy-pipeline-clinic.md` with your answers. Before you do, run
`git status --short src` and confirm it prints nothing: every 🔨 experiment is reverted.
