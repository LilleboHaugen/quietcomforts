# Original mod reviews

Source read at the versions in the `Custom Mod (1)` profile (Minecraft 26.3, Fabric).
For each mod: what it does, every option we need for 100% parity, bugs found, and how we'll do it.

Legend: 🐞 bug · ⚠️ performance or design problem · ✅ fine as is

Your current configs for all 15 mods are at their **default values**, so "100 % parity" = matching the defaults listed below.

## Summary

| # | Mod | Size of job | Worst finding | Libraries it frees up |
|---|---|---|---|---|
| 1 | No Crop Trample | tiny | none | none |
| 2 | Cut Through | small | fragile 3-part injection | none (Puzzles Lib still needed) |
| 3 | AttributeFix | small | dedicated server clamps HP of spawn-chunk mobs | none (Prickle still needed by Ench. Descriptions) |
| 4 | Durability Tooltip | small | bar shows empty at 1–4 % | none (SuperMartijn config lib still needed by Chunk Loaders) |
| 5 | Leaves Be Gone | medium | 6 mixins incl. chunk save format, for something vanilla ticks can do | none (Puzzles Lib) |
| 6 | Nether Portal Fix | small | junk NBT on every entity that uses a portal; big portals don't match | **Balm** (with Trash Slot) |
| 7 | Clumps | small | **XP duplication** when removed / toggled off; lag spike at XP farms | none |
| 8 | Yeetus Experimentus | tiny | debug class export left on | none |
| 9 | Let Me Despawn | medium | Almanac hooks every item copy / slot read | **Almanac** |
| 10 | Stack Refill | medium | refills hand when you throw items out of the inventory screen | **Collective** (with Healing Campfire) |
| 11 | Right Click Harvest | medium | others don't hear/see harvesting | **JamLib** (Architectury stays only if something else needs it) |
| 12 | Healing Campfire | small | scans every campfire in the dimension; first match, not nearest | **Collective** (with Stack Refill) |
| 13 | Trash Slot | **large** | Shift+Delete can craft from the output slot and delete it | **Balm** (with Nether Portal Fix) |
| 14 | NERB | **large** | its default setting deletes all players' recipe progress | none (Perception still needs ShatterLib) |
| 15 | Crops Love Rain | small | bamboo saplings always grow 2× even when off; `0` crashes | none (Forge Config API Port still needed) |

---

## 1. No Crop Trample (nocroptramplelite 0.3.0)
**What it does:** `@WrapOperation` around `FarmlandBlock.turnToBaseBlock(...)` inside `fallOn`, so fall damage still applies.
**Options:** `preventTrampling` (default true). The code is ready for per-entity filtering, but that isn't implemented.
**Findings**
- ✅ The hook is correct and minimal. Modded farmland that extends `FarmlandBlock` is covered too.
- ⚠️ Config is read once at startup and needs a restart to change.
- 🐞 (minor) Writes a default config even when the existing file is broken. Log-and-default is fine, but the user isn't told in game.

**How we'll do it:** the same one-wrap hook, reading our live config so the toggle works right away without a restart.

---

## 2. Cut Through (cutthrough 26.3.0) - client
**What it does:** in `LocalPlayer.pick(...)` it runs an extra block raycast using `ClipContext.Block.COLLIDER` (ignoring blocks you can walk through), up to entity reach. That longer ray is used for the entity search. If no entity is found, it puts the original (outline) block hit back.
Also, `targetAliveOnly` (default true) adds `Entity::isAlive` to both entity filters, and sets `gameMode.destroyDelay = 5` after hitting a living entity. That stops the grass behind a mob from being broken on the next tick when the mob dies.
**Options:** `targetAliveOnly` (true).
**Findings**
- ✅ Logic is sound. Cost is one extra `clip()` per frame, which is negligible.
- ⚠️ Spread over 3 injections plus `@Share` state into one method. It's fragile across MC updates. We can do it as one `@WrapMethod` / `@ModifyReturnValue` with all the logic in one helper.
- ⚠️ It reaches *every* non-collision block: torches, buttons, signs, banners, flowers, crops, vines, cobweb, nether/end portal blocks, scaffolding when not standing on it. That's intended, but worth knowing.
- 🐞 (minor) The `destroyDelay` hack runs on any attack where the target is alive, even with nothing behind it. Harmless.

**How we'll do it:** one helper that computes the collider raycast and the entity search, then falls back. Same `targetAliveOnly` sub-option.

---

## 3. AttributeFix (26.3.0.1) - both sides
**What it does:** at `CLIENT_STARTED` (client) / `SERVER_STARTED` (dedicated server only), loops over every `RangedAttribute`. It writes **one JSON file per attribute** (`config/attributefix/<ns>/<path>.json`) and uses an accessor to replace `minValue`/`maxValue`.
**Options:** per attribute `modify_range`, `min`, `max`. Only 5 are on by default: `max_health`, `armor`, `armor_toughness`, `attack_damage`, `attack_knockback`, all raised to 1,000,000. The Modrinth page still lists follow range, knockback resistance, movement speed, attack speed and luck, but the code does **not** change those. The description is out of date.
**Findings**
- 🐞 **On a dedicated server the caps are raised at `SERVER_STARTED`, after spawn chunks and their entities are already loaded.** Any entity in those chunks with more than 1024 max health has its health clamped while loading, and the HP is lost permanently.
- 🐞 Bad config (`min >= max`) **throws and crashes the game** instead of falling back.
- ⚠️ Creates around 30+ tiny config files.

**How we'll do it:** raise the caps right after registry setup, before any world loads, on both sides. Settings go into our single config file, as a list of attribute → max. Requires a restart, and the screen will say so.

---

## 4. Durability Tooltip (1.2.0a) - client
**What it does:** `ItemTooltipCallback` appends one line to damageable items.
**Options:** `tooltipStyle` NUMBERS/BAR/TEXT (NUMBERS), `showTooltipHint` (true), `tooltipColorStyle` BASE/GOLD/VARYING (VARYING; green ≥40 %, gold ≥10 %, red), `baseTooltipColor` (GRAY), `onlyVanillaTools` (false), `showWhenFull` (true), `showWhenBroken` (true), `blackListedMods` ("tconstruct,supplementaries").
It hides itself when F3+H advanced tooltips are on *and* the item is damaged, because vanilla shows durability then.
**Findings**
- 🐞 BAR mode uses `Math.round`, so 1–4 % durability shows an **empty bar** (looks broken) and 96 % shows a full one.
- 🐞 With advanced tooltips on and the item undamaged, the line is added *below* the item ID / component lines instead of with the item info.
- ⚠️ Checks the blacklist (a registry lookup) *before* checking `isDamageableItem`. So every tooltip of every item, including dirt, does the lookup. Cheap, but in the wrong order.

**How we'll do it:** same three styles and options. Bar rounds up for any non-zero durability. Cheap checks run first. The line goes in before the advanced-info lines.

---

## 5. Leaves Be Gone (26.3.0) - server
**What it does:** builds a **whole second scheduled-tick system**: its own `LevelTicks` on `ServerLevel` and `LevelChunkTicks` on every chunk, plus a custom NBT key `leavesbegone:random_block_ticks` saved into every chunk file. That's 6 mixins. When a scheduled block tick turns a `#minecraft:leaves` block from "not randomly ticking" into "randomly ticking" (= decaying), it schedules a forced `randomTick` 5–20 ticks later.
**Options:** `minimumDecayTicks` (5), `maximumDecayTicks` (20), `ignoreOtherLeaveTypes` (false, plus data tags `leavesbegone:<ns>/<leaf>` that group leaf types).
**Findings**
- ⚠️ Very heavy machinery for the job. Mixins into chunk serialization are the kind that break worlds when something goes wrong. The author's own comment says null values "sometimes cause the game to hang".
- ⚠️ Leftover cleanup code schedules a `TickTask` on **every chunk load, forever**, for a data attachment from older versions.
- 🐞 Off-by-one: `min + nextInt(max - min)` never reaches `max`. With `min > max` the range quietly collapses to `min`.
- 🐞 Fires a single forced `randomTick`. For leaves whose random tick does more than decay (modded fruit leaves), one attempt can "miss", and the leaf then waits for vanilla random ticks.
- ⚠️ `tickBlock` HEAD reads the block state again for **every scheduled block tick in the world** (redstone, water, everything), not only leaves.

**How we'll do it:** use the **vanilla scheduled-tick system** (already saved with chunks, no custom NBT). When a leaf's distance update makes it decay, note a decay time `min..max` ticks ahead (in memory) and schedule a block tick for then. Vanilla lets neighbouring leaves schedule 1-tick updates on each other while a tree falls apart, so an early tick just runs the distance update and reschedules for the remaining time. At or after the decay time a still-disconnected leaf decays like vanilla (drops included), with a few retries if its random tick didn't remove it. Detection follows the original (`#leaves` that random-tick), guarded by vanilla's distance/persistent properties where present. Keep `ignoreOtherLeaveTypes`, reading both our group tags and the original's `leavesbegone:` tags.

---

## 6. Nether Portal Fix (26.3.0.1) - server
**What it does:** on Overworld↔Nether travel it stores `{fromDim, fromPos(arrival spot), toPos(portal you left)}` in the player's persistent NBT (through Balm). When you enter a portal within 4 blocks of a stored arrival spot, `findClosestPortalPosition` is redirected to the stored portal, if that portal still exists.
**Options:** none.
**Findings**
- 🐞 **Reading writes data:** `getPlayerPortalList()` always `put`s an (empty) list into persistent data. It's called for *every entity* that goes through a portal (items, mobs, minecarts), so each of them gets a junk `ReturnPortalList` tag saved.
- 🐞 Matching is "within 4 blocks of where you arrived". In a big portal (up to 21×21), stepping back in at the other end misses the match and you get vanilla behaviour, which is the exact problem the mod exists to fix.
- 🐞 The list never shrinks. Destroyed portals stay in player data forever, and every portal use scans the whole list.
- 🐞 `removeReturnPortal` ignores the target dimension (the author's comment admits it).
- ⚠️ Logs `"No return portal found"` at INFO on every untracked portal trip, which spams the server log.
- ⚠️ Pulls in Balm (a big library) just to get a persistent-data map.

**How we'll do it:** a Fabric data attachment on the player (kept on death). Match by **the whole portal frame** (the portal rectangle) instead of a 4-block radius. Remove entries whose portal is gone when they're checked, and cap the list. Only players get data. Logging at debug only.

---

## 7. Clumps (26.3.2) - server
**What it does:** XP orbs within 1 block merge whatever their value. Each orb keeps a `Map<value, count>`. Picking up ignores `takeXpDelay`, so it's instant. On pickup it runs mending repair once **per original orb**, then gives the rest as XP.
**Options:** none (it has API events for other mods; nothing in this pack uses them).
**Findings**
- 🐞 **XP duplication if the mod is removed:** the orb's vanilla `value` becomes the *total* and vanilla `count` becomes the *number of merged orbs*. Vanilla gives `value × count`, so without Clumps every saved clumped orb pays out total × N. For us this also matters when the toggle is switched **off** with clumped orbs in the world.
- ⚠️ **Lag spike at XP farms:** pickup loops `amount` times per value and calls `repairPlayerItems` each time. Every call does `getRandomItemWith` (builds a list of the player's items). One orb clumped from 50 000 farm orbs = 50 000 inventory scans in one tick.
- 🐞 `count` is computed from the map *before* the new orb is merged in (in `tryMergeToExisting` and `merge`), so it's always one behind.
- 🐞 Value sum can overflow `int` with huge farms. It goes negative and the payout breaks.
- ⚠️ Every merge rebuilds the map with Streams and boxed Integers.

**How we'll do it:** keep vanilla `count = 1` and `value = total`, so turning the toggle off or removing the mod is always safe. Vanilla saves the value as a short, so a clump stops growing at 32,767 and nearby orbs start a new one. Vanilla already sizes the sprite from the value, so no per-value map is needed. On pickup, repair once with the total (vanilla's recursion spreads it over items), then give the rest. Same instant pickup.

---

## 8. Yeetus Experimentus (26.3.0.1) - client
**What it does:** 3 tiny client mixins. It forces the `unstable` flag to false when opening a world, forces `Lifecycle.stable()` when confirming world creation, and passes `showWarning=false` when applying datapacks on the Create World screen.
**Options:** none.
**Findings**
- 🐞 `@Debug(export = true)` was left in the release build. Mixin writes the transformed `WorldOpenFlows` class to `.mixin.out/` in your instance folder on every launch.
- ⚠️ Captures a local variable by name (`"unstable"`), which breaks easily on MC updates.

**How we'll do it:** the same three effects, with ordinal or `@Local` type matching instead of names. No debug export.

---

## 9. Let Me Despawn (1.26.11.1) + Almanac (1.26.11.1) - server
The public source is out of date (1.4.4 for 1.21), so this review comes from the jar's bytecode.
**What it does (much more than the Modrinth page says):**
- **Pickup:** snapshots `persistenceRequired` before `setItemSlotAndDropWhenKilled` / `equipItemIfPossible` and puts it back afterwards, so picking up an item no longer makes a mob permanent. Picked-up slots are saved as a bitmask (`almanac_picked_slots`) in the mob's NBT.
- **Despawn:** just before vanilla despawns a mob, it drops only the *picked-up* items (skipping Curse of Vanishing), plus an enderman's carried block. It cancels the despawn if the mob holds a "persistence enabler" item, or a trial spawner is still counting it.
- **Endermen:** carrying a block no longer counts as a reason to stay. They can despawn and drop the block.
- **Dispensers:** armor put on a mob by a dispenser is treated the same way.
- **Spawners:** mobs from monster spawners and trial spawners have `setPersistenceRequired()` cancelled (unless named). Trial-spawner mobs are kept until the spawner releases them.
- **Commands** (admin): `/letmedespawn add|remove <mob>`, `addPersistenceEnabler|removePersistenceEnabler <item>`, `standardSpawnerDespawn <bool>`, `trialSpawnerDespawn <bool>`.

**Options:** `mobNames` (["corpse:corpse"]), `persistenceEnablers` ([]), `enableStandardSpawnerDespawn` (true), `enableTrialSpawnerDespawn` (true). It also has menu background picture/video/music settings from its config library, which we won't copy.
**Findings**
- ⚠️ **Almanac hooks `ItemStack.copy`, `split`, `isSameItemSameComponents` and `Slot.getItem/set/mayPlace`**: some of the hottest code in the game, running thousands of times per frame. It does that to strip empty `custom_data` from stacks. It even *changes stacks while comparing them*, and changes them on the client during rendering. Removing LMD also removes Almanac and this side effect. Vanilla 26.3 already drops empty custom data, so nothing is lost.
- ⚠️ Cancelling a despawn at the "far away" check runs again *every tick* for every such mob more than 128 blocks away. For trial-spawner mobs whose spawner isn't known, it can scan the block entities of nearby chunks each time.
- ✅ (checked against 26.3 source) Leashed and riding mobs aren't affected, because vanilla keeps them through `requiresCustomPersistence()`, not `setPersistenceRequired()`. The only real side effect of cancelling `setPersistenceRequired()` for spawner mobs: a spawner-born **piglin that is bartering** can still despawn.
- ⚠️ Snapshot-and-restore across two injections (state kept in fields) is fragile when other mods call those methods re-entrantly.

**How we'll do it:** intercept the exact `persistenceRequired = true` write in the pickup and equip methods instead of snapshot/restore. Keep a picked-slot bitmask in our own NBT key. Handle despawn with one conditional wrap around `discard()`, with the "kept" decision cached per mob so far-away mobs don't redo the work every tick. Same lists and commands.

---

## 10. Stack Refill (6.2) + Collective - server
**What it does:** a static list of pending refills, processed at the start of the next server tick, fed by Collective's events (item use finished, item "destroyed", item tossed, right-click item, right-click block). It refills the hand from main inventory slots 35→9, plus other hotbar slots if allowed. Items match by item type plus potion contents. Per-player opt-out through an entity tag (`/stackrefill toggle|enable|disable`). Skips creative and spectator.
**Options:** `refillBlocksAndItems`, `refillToolsAndWeapons`, `refillAfterDroppingLastItem`, `refillBuckets` (all true), `refillFromOtherHotbarSlots` (false), `itemBlacklist`, `itemWhitelist` (wildcards; no namespace = any mod).
**Findings**
- 🐞 **Tossing from the inventory screen refills your hand:** the toss event fires for *every* drop, including throwing items out of an open inventory (the `thrownFromHand` flag is ignored). If your selected hotbar slot is empty and you throw out a single item from your inventory, another one of it jumps into your hand.
- 🐞 **Tool-break detection is guesswork:** Collective queues a check whenever an item with **< 3 durability** mines a block or hits a mob, then checks a tick later whether the stack became empty. Breaks that don't go through those paths (bows, crossbows, shields, shears, flint & steel, hoes tilling, axes stripping) only get caught by the "after any right click, is the hand empty?" fallback.
- 🐞 Block right-click only queues a refill if the stack has **≤ 26** items: an arbitrary magic number.
- 🐞 The pending list is static and holds `Player` objects. Players who disconnect with a refill pending, or a quit-and-reopen in singleplayer, can leave stale entries that touch a removed player's inventory.
- ⚠️ "Same item" ignores components. You can get a different firework duration, banner pattern, player head, enchanted book, or a *different shulker box with other contents* (the docs suggest blacklisting shulker boxes for this reason).
- ⚠️ Every right-click with any item allocates a copy of the stack for the pending check.

**How we'll do it:** one precise hook. Vanilla `LivingEntity.onEquippedItemBroken` covers every tool/weapon break, plus "hand went from X to empty/container item" checks right after the server handles use, place, eat/drink-finish and drop-from-hand. No pending lists, no durability guess. Match exact components for stackables and item type for damageable items (damage always differs). Same options. The per-player toggle is stored in a player data attachment instead of an entity tag.

---

## 11. Right Click Harvest (4.7.2) - server (+ client for sound)
**What it does:** Architectury `USE_BLOCK` event, main hand only, not while sneaking. Harvests mature `CropBlock` / `CocoaBlock` / `NetherWartBlock`: drops loot (Fortune from the held item), removes one seed for replanting, resets age. For sugar cane and cactus it breaks from the 2nd block up. Hoe radius uses item tags: low tier = plus shape r1, mid = 3×3, high = diamond shape r2. Hoe loses 1 durability **per crop**. Fires Fabric `PlayerBlockBreakEvents` so claim mods can block it.
**Options:** `requireHoe` (false), `harvestInRadius` (true), `hungerLevel` NONE/LOW/NORMAL/HIGH (NONE), `experienceType` NONE/COST/REWARD (NONE). Data tags: `blacklist` (FD tomatoes), `hoe_never_required` (cocoa), `radius_harvest_blacklist` (cocoa, cane, cactus), `low/mid/high_tier_hoes` (~95 modded hoes).
**Findings**
- 🐞 **Other players don't hear or see the harvest:** the sound is played only on the harvesting client (`player.playSound` on the client side). There are no break particles and no game event, so sculk sensors don't react either.
- 🐞 The client always returns SUCCESS for a mature crop, even when the server will refuse (claims, hunger). The arm swings and the sound plays with nothing happening.
- 🐞 XP cost mode checks for **2 levels** but takes **0–2 points**.
- 🐞 If no seed is in the drops (some modded crops, or seeds that are the crop itself with an unlucky roll), the replant is free.
- ⚠️ Only `CropBlock` subclasses count as "crops". FD rice isn't one. Fine for this pack, but "99.9 % of modded crops" is optimistic.

**How we'll do it:** the server does the harvest with proper world events (`levelEvent` break particles + sound for everyone, `gameEvent` BLOCK_DESTROY/PLACE). The client predicts from its own config (arm swing), as the original does. Same options and tag names, plus the hoe hint, an `AFTER_HARVEST` event, no harvesting in adventure mode, and no free replant when no seed dropped.

---

## 12. Healing Campfire (7.1) + Collective - server
**What it does:** every 40 ticks per player, walks Collective's list of **every cached campfire block entity in the dimension**, picks the **first** one within radius, gives the player its effects (refreshed at half duration), then gives non-monster mobs in a cube around that campfire the same effects.
**Options:** `checkForCampfireDelayInTicks` (40), `healingRadius` (16), `effectDurationSeconds` (60), `regenerationLevel` (1), `campfireEffects` ("minecraft:regeneration"), `healPassiveMobs` (true), `mobsThatAreNotHealed`, `secondsAfterMobDamageBeforeHealing` (0), `hideEffectParticles` (true), `campfireMustBeLit` (true), `campfireMustBeSignalling` (false), `enableEffectForNormalCampfires` / `…SoulCampfires` (true), plus soul-campfire versions of radius/duration/level/effects, and `soulCampfiresHealHostileMobsInstead` (false).
**Findings**
- 🐞 **First match, not nearest:** campfires are checked in cache order. A soul campfire set to "heal hostiles instead" that happens to be first **blocks** a normal campfire right next to you.
- ⚠️ **Scans every campfire in the dimension**, for every player, every 2 s. Your pack has WildCamps (300+ camp variants), Towns & Towers and villages, so that's a lot of campfires. Collective's cache is a `CopyOnWriteArrayList`, which **copies the whole list on every campfire chunk load/unload**, and removal loops over it.
- 🐞 Player range is a sphere (`closerThan`) but mob range is a cube (AABB), so corner mobs get healed outside the radius.
- 🐞 "Passive mob" = any non-monster `LivingEntity`, which includes **armor stands** (they get regeneration).
- 🐞 `hideEffectParticles` also hides the **HUD effect icon** (the `visible=false` constructor hides both).
- ⚠️ The effect list and the excluded-mob list are re-parsed from strings for every entity on every check.
- ⚠️ Mobs are only healed while a player is near, and they're processed once *per nearby player*.

**How we'll do it:** look only at block entities in chunks within the radius (campfires are block entities, so this is a cheap lookup), and choose the **nearest qualifying** campfire. Use the same sphere for players and mobs. Lists are parsed once when the config changes. Skip armor stands / non-`Mob` entities. Particles and icon are separate settings (both on/off kept identical by default for parity).

---

## 13. Trash Slot (26.3.0.2) + Balm - client + server
**What it does:** a draggable trash slot drawn on container screens (data-driven layouts per menu type, snap points, lock, per-screen enabled/position saved in `TrashSlotSaveState.json`). Click to trash, click again to take the last item back, right-click for single items. Keys: toggle slot (T), toggle lock (unbound), Delete (delete hovered stack), Shift+Delete (delete all matching). The server keeps the last trashed stack and clears it on join/respawn. JEI exclusion area so it doesn't overlap JEI.
**Options:** `instantDeletion` (false), `enableDeleteKeysInCreative` (true), `enableHints` (true), `allowDeletionWhileTrashSlotIsInvisible` (false), `deletionDenyList` ([]), plus item tag `trashslot:cannot_delete`.
**Findings**
- 🐞 **Shift+Delete can craft and then delete:** "delete all" loops over **every slot in the open menu**, and only the first slot is checked for `ResultSlot`. If the crafting output matches the item you're deleting, it gets *picked up* (which crafts it and uses up the ingredients) and then trashed.
- 🐞 "Delete all" also deletes matching stacks in the **open chest**, not only your inventory, and every stack overwrites the trash slot, so **only the last stack can be undone**.
- ⚠️ The trashed item is written to the player's persistent NBT but wiped on every join, so saving it does nothing.
- ⚠️ This is the biggest feature on the list: a custom slot UI, dragging and snapping, layout data for every vanilla/modded screen, hints, 4 keybinds, networking, JEI integration.

**How we'll do it:** same UI and behaviour. "Delete all" only touches the player's own inventory slots, never result slots, and keeps a small undo history instead of one item. Trash state is kept in memory only, cleared on join as now.

---

## 14. NERB - Not Enough Recipe Book (0.6.2) + ShatterLib - client + server
**What it does:** **12 mixins**. Client: hides or disables the recipe book button, or makes it toggle JEI. Stops the client from building recipe book collections and drops recipe book packets. Server: stops recipe unlocks and recipe book syncing, and skips registering the hidden "recipe unlock" advancement listeners (a real server performance win). Optional DISCOVERED mode, recipe white/blacklists with regex, and cleaning saved recipe progress out of player files.
**Options:** client `buttonMode` HIDDEN/INACTIVE/TOGGLE/RECIPE_BOOK (HIDDEN). Server `recipeBookMode` DISABLED/DISCOVERED (DISABLED), `recipeWhitelist`, `recipeBlacklist`, `clearRecipeBookData` (**true**).
**Findings**
- ⚠️ **`clearRecipeBookData = true` (your current setting) permanently deletes every player's unlocked recipes** from the save the next time they're saved. If you ever remove NERB or turn the toggle off, the recipe book starts empty. For an "off by default" toggle in our mod, this has to be opt-in with a clear warning.
- 🐞 `ButtonMixin` declares `shouldTakeFocusAfterInteraction()` without `@Override`/`@Unique`. Mixin silently merges it in, which is fragile and can collide with other mods.
- ⚠️ Lots of surface (recipe manager, recipe book, packets, advancements, player NBT codecs) for "hide a button". It has to be on both sides.

**How we'll do it:** doable at full parity, but it's the most invasive one. Changing it needs a world rejoin.

---


**What it does:** separate mixins on Crop, Stem, Sapling, Sugar Cane, Sweet Berry, Cocoa, Bamboo, Bamboo Sapling. If it's raining at the block, a 1-in-N chance per random tick to grow one extra stage.
**Options:** `use_rain_growth_speed` (true), `rain_growth_speed` (10), `use_individual_speeds` (false), per-crop speeds for bamboo/cocoa/crops/sapling/sugar cane/sweet berry (10), `separate_stem_speed` (false), melon/pumpkin speed (10), debug `debug_mode`, `halt_regular_growth`.
**Findings**
- 🐞 **Bamboo saplings never call the rain/chance check.** They get an extra growth on *every* random tick, rain or shine, even with `use_rain_growth_speed = false`. So bamboo shoots in your world grow about twice as fast all the time.
- 🐞 **Stems keep their "extra growth" counter on the shared Block object**, so one melon stem's banked growth is spent by any other stem anywhere. It also logs `"grew an extra state"` at **INFO on every extra stem growth, ignoring debug mode** (log spam when it rains).
- 🐞 `rain_growth_speed = 0` → `random.nextInt(0)` → **crash** on the first random tick.
- 🐞 In global-speed mode, a per-crop value of 0 still turns that crop off (the global setting is checked after the per-crop one).
- 🐞 Bamboo uses `level.isRaining()` (anywhere in the world) instead of rain *at that spot*, so bamboo in deserts or snowy biomes speeds up too.
- 🐞 Sugar cane: the extra growth resets `AGE` to 0, then vanilla code right after overwrites it with the old age + 1, so the reset is lost.

**How we'll do it:** one shared "extra growth in rain" check (rain *at the position*, guarded range ≥ 1). Hooks per block type with no shared mutable state. Logging only in debug. Same option set.
