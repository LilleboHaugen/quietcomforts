Small comforts, light gameplay tweaks and a handful of fixes for Fabric, each one its own switch.

**Everything is off until you turn it on.** Pick the few you like in Mod Menu → Quiet Comforts. A feature that's off
does no work and saves nothing to your worlds, so you can try one and switch it back off without a trace.

## Comforts
Conveniences that save clicks without changing how the game plays.

- **Easy Harvest**: right-click a ripe crop to harvest and replant it in one go. Sugar cane and cactus are cut above
  the bottom block. Copper and better hoes harvest the crops around the one you click too. Sneak to use the block
  normally.
- **Hand Restock**: when you use up the last item in your hand (placing, eating, throwing, a tool breaking), the same
  item moves in from your inventory.
- **Inventory Sorting**: a small button sorts a chest or your inventory, by creative tab, name, item ID or amount.
  Middle-click sorts whatever is under the mouse. Partial stacks are merged, and slots with special rules are left
  alone.
- **Trash Can**: a small button by your inventory deletes the stack you're holding. Changed your mind? Click it again
  with an empty hand to take the stack back, until you close the screen.
- **Fuel Slot First**: shift-clicked coal always lands in a furnace's fuel slot, even when a mod gives coal a recipe.
- **Quick Leaf Decay**: leaves fall within a second or so after you cut down a tree, with their usual drops. Each leaf shrinks away and bursts with a soft pop.
- **Durability in Tooltips**: see how much durability an item has left, as numbers, a bar or words.
- **Mod Name in Tooltips**: see which mod an item comes from, at the bottom of its tooltip, in every menu.
- **Swing Through Grass**: hit mobs behind tall grass and flowers without mowing the grass first.
- **Hide Own Effect Particles**: your own potion swirls stop drifting across your view in first person.

## Tweaks
Small changes to how the game plays.

- **Sturdy Farmland**: jumping or landing on farmland no longer tramples it.
- **Rain Boosts Growth**: crops, saplings, sugar cane, berries, cocoa and bamboo grow faster while it rains on them.
- **Cozy Campfires**: resting near a lit campfire slowly heals you, and friendly animals too.

## Fixes & Performance
Vanilla annoyances, lag and limits.

- **Merge XP Orbs**: nearby experience orbs merge into one and are collected the moment you touch them. Far fewer
  orbs around mob farms.
- **Tidy Despawning**: mobs that picked up items can still despawn, dropping exactly what they picked up. Endermen
  holding a block can too. Named mobs always stay.
- **Portal Memory**: going back through a Nether portal brings you out where you came in, not at whichever portal
  happens to be closest.
- **Higher Attribute Limits**: lifts vanilla's caps on max health, armor and attack damage, so gear that pushes them
  higher actually works.
- **Skip Experimental Warning**: no more warning screen for experimental world settings.

## Good to know
- **Needs** [Fabric API](https://modrinth.com/mod/fabric-api). The settings screen needs
  [YACL](https://modrinth.com/mod/yacl) and [Mod Menu](https://modrinth.com/mod/modmenu).
- **Servers:** install it on the server for the gameplay features. Inventory Sorting and Trash Can need it on both the
  server and the client. Settings live in `config/quietcomforts.json`.
- **Pack makers:** data pack tags control Easy Harvest (`quietcomforts:easy_harvest/never_harvest`, `.../no_area`,
  the hoe tiers), what the Trash Can refuses (`quietcomforts:cannot_trash`) and which fuels go to the fuel slot first
  (`quietcomforts:fuel_slot_first`).
- **Open source** under CC0: [source code and issues on GitHub](https://github.com/LilleboHaugen/quietcomforts).
