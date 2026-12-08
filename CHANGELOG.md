# Changelog

## 1.1.1 (Minecraft 26.3)

**Comforts**
- New: Fuel Slot First. Shift-clicking coal, charcoal or a block of coal into a furnace, smoker or blast furnace
  fills the fuel slot, even when a mod gives the item a recipe there. More items can be added with the item tag
  `quietcomforts:fuel_slot_first`.
- Quick Leaf Decay: each leaf now pops when it decays. It swells a little, shrinks away and bursts into leaf
  particles with a soft pop sound, in its own biome colour. Players without the mod on their client still get the
  burst and the sound.
- Easy Harvest: removed area harvesting with better hoes, along with its setting and the tags
  `quietcomforts:easy_harvest/no_area`, `.../low_tier_hoes`, `.../mid_tier_hoes` and `.../high_tier_hoes`.

**Tweaks**
- Removed Rain Boosts Growth and Cozy Campfires. Their settings are dropped from the config file.

## 1.1.0 (Minecraft 26.3)

**Comforts**
- Mod Name in Tooltips: the item's mod in blue italics at the bottom of every tooltip, like JEI's, in every menu.
  JEI notices it and stops adding its own line.

## 1.0.0 (Minecraft 26.3)

First stable release. Every feature is off until you turn it on in Mod Menu → Quiet Comforts.

**Comforts**
- Easy Harvest: right-click ripe crops to harvest and replant; better hoes harvest an area. In creative, a harvest
  drops nothing, as breaking a block does there.
- Hand Restock: using up the last item in your hand pulls the same item in from your inventory.
- Inventory Sorting: a button (or middle-click) sorts a container or your inventory.
- Trash Can: a button by your inventory deletes the held stack, with an undo until you close the screen.
- Quick Leaf Decay, Durability in Tooltips, Swing Through Grass, Hide Own Effect Particles.

**Tweaks**
- Sturdy Farmland, Rain Boosts Growth, Cozy Campfires.

**Fixes & Performance**
- Merge XP Orbs, Tidy Despawning, Portal Memory, Higher Attribute Limits, Skip Experimental Warning.

**For pack makers and servers**
- Inventory Sorting and Trash Can need the mod on the server too.
- Tags: `quietcomforts:easy_harvest/never_harvest`, `.../hoe_never_required`, `.../no_area`, the hoe tiers
  `.../low_tier_hoes`, `.../mid_tier_hoes`, `.../high_tier_hoes`, and `quietcomforts:cannot_trash`.
- Requires Fabric API 0.166.2 or newer. YACL and Mod Menu are needed for the settings screen.

**Changes from the 0.x test builds**
- Saved Tidy Despawning data moved to `quietcomforts:tidy_despawning`; mobs tagged by a 0.x build lose their mark
  and despawn like vanilla ones.
- The Easy Harvest exclusion tag is now `easy_harvest/never_harvest` and empty by default.
