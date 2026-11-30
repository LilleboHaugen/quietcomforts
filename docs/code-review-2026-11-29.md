# Quiet Comforts 0.1.0 code review (2026-11-29)

There was one review per feature. Every finding was checked against the decompiled 26.3 source, the Fabric API jars and the original mod. ✔ = I double-checked it myself in vanilla code.
**Status: everything below was fixed in 0.2.0 (same day), except where noted.** Durability translations were written fresh (the original's files are "All rights reserved"). Client/server config sync was not added; the descriptions now say which side decides.

## Bugs, most serious first

| # | Feature | Bug | Fix |
|---|---|---|---|
| 1 | XP Clumping ✔ | Vanilla saves orb value as a **short**, so a merged orb above 32,767 XP is corrupted on save, losing or wrapping XP. | Stop merging at 32,767 (check in `canMerge` and `tryMergeToExisting`). |
| 2 | Fast Leaf Decay ✔ | Vanilla removes a tick from its pending set when collecting the batch, before running it. During a tree cascade a neighbour's 1-tick update takes the slot, so the random 5–20 tick delay is ignored and leaves vanish almost at once. A reconnected leaf can wait up to the full delay. | Keep an in-memory "decay at game time" map per level; reschedule early ticks; prune stale entries. |
| 3 | Stack Refill | When a carrot or warped fungus on a stick breaks, vanilla writes the fishing rod into the hand *after* our instant refill, so one stick is lost. The same happens with any caller that sets the hand after `hurtAndBreak`. | Inside a packet handler, leave refilling to `afterAction`; only refill directly from `onEquippedItemBroken` outside handlers. |
| 4 | Stack Refill ✔ | Right-clicking armor (single item) swaps the old piece into the hand, and we then pull in a spare. Empty map → filled map does the same. | For use/interact, refill a non-empty hand only for real remainders (bucket, bottle, bowl, `USE_REMAINDER`); otherwise require an empty hand. |
| 5 | Right Click Harvest ✔ | The XP-cost check uses `totalExperience`, which vanilla leaves stale after level changes from commands, enchanting or anvils. | Check the player's current level/progress (or the original's `experienceLevel >= 2`). |
| 6 | Mob Despawning | Turning the feature off lets picked-up items vanish when the mob despawns, because the drop is skipped. | Always drop picked slots when bits are set; only the keep-rules depend on the toggle. |
| 7 | Mob Despawning | Mob conversion (zombie → drowned etc.) loses our per-mob data, so a picked-up sword can be lost. The original has the same bug. | Move the per-mob data to Fabric attachments with `copyOnDeath` (Fabric copies them on conversion). |
| 8 | Attribute Caps | `NaN`/`Infinity` typed on the screen makes Gson throw while saving, and the screen then can't open again. Values ≥ 2^63 are altered when saved. | Reject non-finite values in the screen and in `sanitize`; format numbers with `BigDecimal`. |
| 9 | Healing Campfire | With particles turned back on, the effect icon stays hidden (the original showed it again). | `showIcon = !(hideParticles && hideIcon)`. |
| 10 | Healing Campfire | Topping up overwrites the visibility of stronger or infinite Regeneration from potions or `/effect`. The original has the same bug. | Skip if the current effect is infinite or stronger. |
| 11 | Durability Tooltip | A damaged item at 95–99 % still shows a full bar. | Cap at 9 segments when damaged. |
| 12 | Right Click Harvest | The surrounding crops are harvested before the clicked one. If the hoe breaks, the clicked crop loses Fortune. The original has the same order. | Harvest the centre first; stop the radius when the hoe is gone. |

## Performance

- **Rain Growth:** sugar cane and bamboo repeat vanilla's checks before reading the toggle, so they cost about twice as much **even when off**. Check `enabled && level.isRaining()` first, and roll the chance before `isRainingAt`.
- **Cut Through:** a second entity scan runs every frame even when it can't find anything new. Skip it when the solid-block hit is no further than vanilla's hit.
- **Return Portals:** vanilla's portal search (up to 128 blocks) still runs when we already have the answer. Use `@WrapOperation` instead.
- **Healing Campfire:** cache "is campfire / is soul" per block, and process each campfire's mobs once per tick, not once per player.
- **Fast Leaf Decay:** don't look up each neighbour's state twice; avoid creating a lambda on every tick.

## Missing from the originals

- **Stack Refill:**
  - `/stackrefill` alias plus usage text, and the original's coloured messages with the player name.
  - Migrate the old `stackrefill.disabled` entity tag.
  - Case-insensitive ID lists.
- **Mob Despawning:**
  - Read Let Me Despawn / Almanac save data (`almanac_picked_slots`, `letmedespawn_*`).
  - Scan nearby chunks for a trial spawner when its position is unknown.
  - Check IDs in commands.
- **Right Click Harvest:**
  - The one-time "use a hoe" warning.
  - An `AFTER_HARVEST` event (or document that it was dropped).
- **Fast Leaf Decay:**
  - Detect decay through `isRandomlyTicking`, so modded leaves with their own distance range work.
  - Also read `leavesbegone:` group tags.
- **Durability Tooltip:**
  - The original's 11 other languages.
  - "Durability:" on its own line in Bar style.
- **Attribute Caps:** warn about IDs that never match; optionally list all attributes.
- **Rain Growth:** debug options `debug_mode` / `halt_regular_growth`. Recommended: leave them out.

## Smaller improvements and documentation

- **Cut Through:** use Fabric's `AttackEntityCallback` instead of the `startAttack` mixin, because the current hook fires even when no attack happens.
- **Return Portals:**
  - Make it work while riding a vehicle (the original can't).
  - Check the world border.
  - Use the non-deprecated `AttachmentRegistry.create`.
- **Right Click Harvest:**
  - Block adventure mode.
  - Fix the free replant.
  - Don't award a "used" stat for air.
  - Use `LevelEvent` constants.
- **No Experimental Warning:** hook `worldGenSettingsLifecycle()` instead of a local-variable ordinal.
- **Mob Despawning:**
  - Mark saddles a player puts on spawner horses/camels/nautiluses.
  - Clear stale slot bits.
  - Save the spawn source by name instead of by number.
- **Descriptions and docs to correct:**
  - No Crop Trample: projectiles never trample anyway.
  - No Experimental Warning: also skips the deprecated and backup prompts.
  - Rain Growth: sugar cane grows a whole block; beetroot/torchflower get 2/3 of the rolls.
  - Attribute Caps: use the same limits on the server and every client.
- **Confirmed fine:** No Crop Trample, No Experimental Warning, Return Portals and Cut Through have no bugs. The core hooks of every feature target the right 26.3 code.
