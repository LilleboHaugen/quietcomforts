# Changelog

## 1.0.1+1.21.1 (Minecraft 1.21.1)

**Fixes**
- Seamless Item Models now closes the gaps properly. The main cause was vanilla pulling each face's texture slightly
  toward its centre when a model is baked, which slid the front and back of an item away from its edges. Item models
  now undo that pull (block models keep it). Side strips on a pixel's left and right edges also grew the wrong way.

## 1.0.0+1.21.1 (Minecraft 1.21.1)

A backport of 1.0.0 to Minecraft 1.21.1, with every feature and setting of the 26.3 version, plus one new toggle.

**New**
- Seamless Item Models (Fixes & Performance): closes the thin see-through lines along the edges of held and dropped
  items. Changing it reloads resources.

**Differences from the 26.3 version**
- Swing Through Grass has no spear handling (1.21.1 has no spears).
- Merge XP Orbs: in 1.21.1 a merged orb keeps the size it showed when it came into view; the XP it holds is right.
- Higher Attribute Limits accepts both the 1.21.1 ids (`minecraft:generic.max_health`) and the newer ones
  (`minecraft:max_health`), so the same config file works on both versions.
- The Easy Harvest low-tier hoe tag has no copper hoe (1.21.1 has none).
- Requires Java 21, Fabric API 0.116.0 or newer, and for the settings screen YACL 3.8 and Mod Menu 11.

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
