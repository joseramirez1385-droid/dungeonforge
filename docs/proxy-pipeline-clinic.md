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

> ✍️ _your answer_

**D1.2** Now move `.then(new DefenseStep())` to the front of `standard()` and run:

```bash
mvn -q test 2>&1 | grep 'ERROR\]   ' | sed 's/:[0-9].*//'
WALK | grep -c 'you for'
WALK | grep -o 'you for [0-9]*' | awk '{s+=$3} END{print s}'
WALK | grep 'DEF' | tail -1 | cut -c1-24
```

Paste the failing tests and the three results. Put the code back.

> ✍️ _your answer_

**D1.3** Which order is correct?

> ✍️ _your answer_

**D1.4** In Week 13's `Combat`, where was this same decision made, and who made it?

> ✍️ _your answer_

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

> ✍️ _your answer_

**D2.2** The log says a Ghoul hit you for −5. Did you gain 5 HP? Find the line that answers that
and quote it.

> ✍️ _your answer_

**D2.3** `MinimumDamageStep` is an *invariant* ("a blow that lands costs at least 1"), not a
*modifier*. What in the code guarantees it stays last? Be exact.

> ✍️ _your answer_

---

## D3 — Pipeline or Chain? · 2 pts

Head First's appendix describes **Chain of Responsibility**: each handler either deals with the
request or passes it to the next one. Our damage code is its cousin, a **pipeline**: every step
runs, and each one transforms the amount.

**D3.1** Fill in the table.

| | Classic chain | `DamagePipeline` |
|---|---|---|
| Who decides whether the next handler runs? | | |
| How many handlers act on one request? | | |
| What does a handler return? | | |

> ✍️ _your answer_

**D3.2** Read `CommandParser.parse()` (Week 7). It checks: blank input → unknown verb → verb not
allowed in this state → build the command. Which family is *that*, and what is your evidence?

> ✍️ _your answer_

**D3.3** Suppose `DefenseStep` were allowed to stop the pipeline when it reduced a blow to zero
or less. Name the rule that would silently stop holding.

> ✍️ _your answer_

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

> ✍️ _your answer_

**D4.3** 🔨 Add this to `LockedChest` and run the tests:

```java
public Chest getSubject() { return subject; }
```
```bash
mvn -q test 2>&1 | grep 'ERROR\]   ' | sed 's/:[0-9].*//'
```

Paste what fails. Then write the two lines of code a `TakeCommand` could now use to empty a locked
hoard. Put the code back.

> ✍️ _your answer_

**D4.4** `TurnSnapshot` needed the contents to make undo work, and it was not given them. What
was it given instead, and why is that safer?

> ✍️ _your answer_

---

## Turning it in

Commit `docs/proxy-pipeline-clinic.md` with your answers. Before you do, run
`git status --short src` and confirm it prints nothing: every 🔨 experiment is reverted.
