#!/usr/bin/env bash
# Week 14 acceptance check. Run from the project root:  bash scripts/verify_wk14.sh
# Every line is one acceptance criterion from docs/sprint-11-plan.md. Nothing here is hidden:
# each check is a grep, a diff, or a named test, and you can run any of them by hand.
set -u
J=src/main/java/dungeonforge
pass=0; total=0
ok()  { total=$((total+1)); if [ "$2" = "$3" ]; then pass=$((pass+1)); printf 'PASS  %s\n' "$1"; else printf 'FAIL  %s   (wanted %s, got %s)\n' "$1" "$3" "$2"; fi; }
code() { [ -f "$1" ] && python3 scripts/codeonly.py "$1" || true; }
allcode() { find src/main/java -name '*.java' -exec python3 scripts/codeonly.py {} \; ; }
n()   { grep -c -- "$1" || true; }
has() { [ -f "$1" ] && echo yes || echo no; }
tested() { # did this test method run and pass?
  if grep -hs "<testcase name=\"$1\"" target/surefire-reports/TEST-*.xml | grep -q '/>'; then echo passed; else echo missing-or-failed; fi; }

echo "== building and testing (this is the slow part) =="
mvn -q test > /tmp/verify_wk14_mvn.log 2>&1; mvnrc=$?
tests=$(grep -h "Tests run:" target/surefire-reports/*.txt 2>/dev/null | awk -F'[:,]' '{s+=$2; f+=$4+$6} END{print s+0" run, "f+0" failed"}')
java -cp target/classes dungeonforge.Main < scripts/walkthrough14.txt > /tmp/verify_wk14_walk.txt 2>/dev/null
ALL=$(allcode)

echo "== US-10.4 =="
ok "US-10.4 AC1  LEVEL_ENTERED has exactly one publisher"            "$(echo "$ALL" | n 'of(EventType.LEVEL_ENTERED')" 1
ok "US-10.4 AC1  a staircase publishes it with depth and theme"      "$(tested goingDownAStaircasePublishesLevelEnteredWithTheNewDepthAndTheme)" passed
ok "US-10.4 AC2  a doorway does not"                                 "$(tested movingWithinALevelPublishesNoLevelEntered)" passed
ok "US-10.4 AC3  Deep Delver can be earned"                          "$(tested reachingLevelThreeUnlocksTheAchievementThatWasUnreachable)" passed
ok "US-10.4 AC4  an item too heavy to take stays where it was"       "$(tested anItemTooHeavyToTakeStaysWhereItWas)" passed
ok "US-10.4 AC5  GameWorld has no populatorFor"                      "$(code $J/core/GameWorld.java | n 'populatorFor(')" 0
ok "US-10.4 AC5  GameWorld no longer imports the populators"         "$(grep -c 'import dungeonforge.factory.*Populator;' $J/core/GameWorld.java || true)" 0

echo "== US-11.1 =="
ok "US-11.1 AC1  damage/Hit.java exists"                             "$(has $J/damage/Hit.java)" yes
ok "US-11.1 AC2  damage/DamageStep.java exists"                      "$(has $J/damage/DamageStep.java)" yes
ok "US-11.1 AC3  trace() shows every step"                           "$(tested traceShowsTheAmountBeforeAndAfterEveryStep)" passed
ok "US-11.1 AC3  order is part of the rules"                         "$(tested orderIsPartOfTheRules)" passed
ok "US-11.1 AC3  every step sees every hit"                          "$(tested everyStepSeesEveryHitBecauseThisIsAPipelineAndNotAChain)" passed
ok "US-11.1 AC3  a null step is refused"                             "$(tested aNullStepIsRefusedWhenItIsAddedNotWhenItIsRun)" passed
ok "US-11.1 AC4  three Week 13 steps exist"                          "$(ls $J/damage/StateMultiplierStep.java $J/damage/RangedPenaltyStep.java $J/damage/MinimumDamageStep.java 2>/dev/null | wc -l | tr -d ' ')" 3
ok "US-11.1 AC5  Combat deals what the pipeline says"                "$(tested combatDealsWhateverThePipelineSays)" passed
ok "US-11.1 AC6  Combat: damageFrom is deleted"                      "$(code $J/core/Combat.java | n 'damageFrom')" 0
ok "US-11.1 AC6  Combat: no 0.8"                                     "$(code $J/core/Combat.java | n '0\.8')" 0
ok "US-11.1 AC6  Combat: no damageMultiplier"                        "$(code $J/core/Combat.java | n 'damageMultiplier')" 0
ok "US-11.1 AC6  Combat: one place hurts the player"                 "$(code $J/core/Combat.java | n 'player.takeDamage(')" 1
ok "US-11.1 AC7  240 cases match Week 13's arithmetic"               "$(tested theThreeStepsReproduceWeek13ForEveryAttackStateAndKind)" passed

echo "== US-11.2 =="
ok "US-11.2 AC1  damage/DefenseStep.java exists"                     "$(has $J/damage/DefenseStep.java)" yes
ok "US-11.2 AC2  standard() lists four steps in order"               "$(tested theStandardPipelineListsItsRulesInOrder)" passed
ok "US-11.2 AC2  defense after multipliers, before the floor"        "$(tested defenseComesOffAfterTheMultipliersAndBeforeTheFloor)" passed
ok "US-11.2 AC2  a small blow still costs one"                       "$(tested aBlowSmallerThanTheDefenseStillCostsOne)" passed
ok "US-11.2 AC3  worn armor adds to defense"                         "$(tested wornArmorAddsToDefenseAndComesOffAgain)" passed
ok "US-11.2 AC3  armor takes its defense off each blow"              "$(tested armorTakesExactlyItsDefenseOffEveryBlowThatClearsTheFloor)" passed
ok "US-11.2 AC4  equip refuses nothing in the walkthrough"           "$(n 'cannot equip' < /tmp/verify_wk14_walk.txt)" 0
ok "US-11.2 AC4  equip still refuses a potion"                       "$(tested equipStillRefusesWhatIsNeitherWeaponNorArmor)" passed
ok "US-11.2 AC5  undo takes armor off again"                         "$(tested equipPutsArmorOnAndUndoTakesItOffAgain)" passed
ok "US-11.2 AC6  what you drop you no longer wield or wear"          "$(tested whatYouDropYouNoLongerWieldOrWear)" passed
ok "US-11.2 AC7  Combat never mentions defense"                      "$(code $J/core/Combat.java | n 'getDefense')" 0
ok "US-11.2 AC7  one line registers DefenseStep"                     "$(code $J/damage/DamagePipeline.java | n 'new DefenseStep()')" 1
ok "US-11.2      the walkthrough is survived"                        "$(n 'You die in the dark' < /tmp/verify_wk14_walk.txt)" 0

echo "== US-11.3 =="
ok "US-11.3 AC1  items/Key.java exists"                              "$(has $J/items/Key.java)" yes
ok "US-11.3 AC2  a locked chest shows nothing inside"                "$(tested aLockedChestAnswersLikeAnItemAndShowsNothingInside)" passed
ok "US-11.3 AC3  only the key that fits opens it"                    "$(tested onlyTheKeyThatFitsOpensIt)" passed
ok "US-11.3 AC4  the proxy never hands out the real chest"           "$(tested theProxyNeverHandsOutTheRealChest)" passed
ok "US-11.3 AC5  undo relocks and refills"                           "$(tested undoRelocksTheChestAndPutsBackWhatWasTakenFromIt)" passed
ok "US-11.3 AC6  RoomPopulator has the present() hook"               "$(code $J/factory/RoomPopulator.java | n 'protected Item present(')" 1
ok "US-11.3 AC7  every dungeon locks its hoard and places the key"   "$(tested everyDungeonLocksItsHoardAndLeavesTheKeyAtTheEntranceOfTheSameLevel)" passed
ok "US-11.3 AC8  take cannot reach inside until unlocked"            "$(tested takeCannotReachInsideUntilTheChestIsUnlocked)" passed
ok "US-11.3 AC8  unlock needs a key that fits"                       "$(tested unlockNeedsAKeyThatFits)" passed
ok "US-11.3 AC8  the walkthrough opens the hoard"                    "$(n 'Hoard opens' < /tmp/verify_wk14_walk.txt)" 1
ok "US-11.3 AC9  look lists contents only when open"                 "$(tested lookListsTheContentsOnlyOnceTheChestIsOpen)" passed
ok "US-11.3 AC10 CompositeIterator does not know about the lock"     "$(code $J/core/CompositeIterator.java | n 'LockedChest')" 0
ok "US-11.3 AC10 TakeCommand does not know about the lock"           "$(code $J/commands/TakeCommand.java | n 'LockedChest')" 0
ok "US-11.3 AC10 exactly three other files name LockedChest"         "$(tested exactlyThreeFilesOutsideTheProxyKnowItExists)" passed

echo "== the suite =="
ok "mvn test exits clean"                                            "$mvnrc" 0
ok "214 tests, none failing"                                         "$tests" "214 run, 0 failed"
echo
echo "$pass / $total"
