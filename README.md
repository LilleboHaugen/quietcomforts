<p align="center">
  <img src="src/main/resources/assets/quietcomforts/icon.png" width="128" height="128" alt="Quiet Comforts icon: a small house under a night sky">
</p>

# Quiet Comforts

Small comforts, light gameplay tweaks, and a few fixes and performance features for Minecraft 26.3 (Fabric).
**Everything is off until you turn it on** in Mod Menu → Quiet Comforts (needs YACL). Settings live in one global
file, `config/quietcomforts.json`, the same for every world.

**Comforts**
- **Easy Harvest**: right-click ripe crops to harvest and replant; better hoes harvest an area.
- **Hand Restock**: using up the last item in your hand pulls the same item in from your inventory.
- **Inventory Sorting**: a button (or middle-click) sorts a container or your inventory.
- **Trash Can**: a button by your inventory deletes the held stack, with an undo until you close the screen.
- **Fuel Slot First**: shift-clicked coal goes to the furnace's fuel slot even when it could also be smelted.
- **Quick Leaf Decay**: leaves fall within a second after a tree is cut, each one shrinking away with a little pop.
- **Durability in Tooltips**: numbers, a bar or words.
- **Mod Name in Tooltips**: which mod an item comes from, at the bottom of its tooltip, in every menu.
- **Swing Through Grass**: hit mobs behind tall grass and flowers.
- **Hide Own Effect Particles**: your own potion/effect swirls aren't shown in first person.

**Tweaks**
- **Sturdy Farmland**: jumping on farmland doesn't trample it.
- **Rain Boosts Growth**: plants grow faster in the rain.
- **Cozy Campfires**: a lit campfire nearby gives Regeneration.

**Fixes & Performance**
- **Merge XP Orbs**: nearby orbs merge and are collected instantly.
- **Tidy Despawning**: mobs holding picked-up items (and spawner mobs) can despawn, dropping what they picked up.
- **Portal Memory**: a Nether portal takes you back out where you came in.
- **Higher Attribute Limits**: lifts vanilla's caps on max health, armor and damage (restart; limits in the config file).
- **Skip Experimental Warning**: no warning screen for experimental world settings.

`docs/` holds the research notes and code review from building the mod.

## Building

Needs JDK 25.

```bash
./gradlew build          # jar in build/libs
./gradlew runAudit       # applies every mixin to 26.3 and exits; fails if a hook no longer fits
./gradlew runAuditServer # the same on a dedicated server
```

## License

Quiet Comforts is open source and dedicated to the public domain under [CC0 1.0](LICENSE): use, change and share it
however you like. Source and issues: <https://github.com/LilleboHaugen/quietcomforts>.
