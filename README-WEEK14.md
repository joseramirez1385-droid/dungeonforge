# Week 14 — Pipeline and Proxy

Version 0.14.0. This is last week's finished project with this week's paperwork added. No
production code has changed yet; `mvn test` is 183/183.

## What you were given

| File | What it is |
|---|---|
| `docs/sprint-11-plan.md` | The four stories, their acceptance criteria and sub-tasks. Start here. |
| `docs/evidence.week14.md` | The measurements. §0–§3 are filled in **before** you write code. |
| `docs/proxy-pipeline-clinic.md` | Part D. Do it after US-11.3 is green. |
| `scripts/walkthrough14.txt` | A fixed 113-command game on the default seed. |
| `scripts/worldcount.jsh` | Three lines of jshell that count loot, monsters and boss-room chests. |
| `scripts/heavytake.jsh` | Drops a 99kg anvil in the room and tries to take it. |
| `scripts/verify_wk14.sh` | 49 acceptance checks. 4 pass on the starter; 49 when you are done. |

## The order

1. `mvn test` → 183. If not, stop and ask.
2. Evidence §0–§3 on the untouched tree.
3. US-10.4 → 188. US-11.1 → 196. US-11.2 → 204. US-11.3 → 214.
4. `bash scripts/verify_wk14.sh` → `49 / 49`.
5. The clinic.

## Try this first

```bash
mvn -q compile
java -cp target/classes dungeonforge.Main < scripts/walkthrough14.txt | tail -5
```

You die in the boss room carrying three pieces of armor you were not allowed to put on. By
Thursday the same 113 commands end with you alive and the hoard open.
