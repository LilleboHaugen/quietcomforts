# Quiet Comforts

Small quality-of-life features for Minecraft 26.3 (Fabric). **Everything is off until you turn it on** in
Mod Menu → Quiet Comforts (needs YACL). Settings live in one global file, `config/quietcomforts.json`, the same for
every world.

**Gameplay**
- **Sturdy Farmland**: jumping on farmland doesn't trample it.
- **Easy Harvest**: right-click ripe crops to harvest and replant; better hoes harvest an area.
- **Rain Boosts Growth**: plants grow faster in the rain.
- **Quick Leaf Decay**: leaves fall within a second after a tree is cut.
- **Portal Memory**: a Nether portal takes you back out where you came in.
- **Cozy Campfires**: a lit campfire nearby gives Regeneration.
- **Tidy Despawning**: mobs holding picked-up items (and spawner mobs) can despawn, dropping what they picked up.
- **Merge XP Orbs**: nearby orbs merge and are collected instantly.
- **Higher Attribute Limits**: lifts vanilla's caps on max health, armor and damage (restart; limits in the config file).
- **Hand Restock**: using up the last item in your hand pulls the same item in from your inventory.

**Interface**
- **Durability in Tooltips**: numbers, a bar or words.
- **Swing Through Grass**: hit mobs behind tall grass and flowers.
- **Hide Own Effect Particles**: your own potion/effect swirls aren't shown in first person.
- **Skip Experimental Warning**: no warning screen for experimental world settings.

`docs/` holds the research notes and code review from building the mod.

## Building

Needs JDK 25.

```bash
./gradlew build          # jar in build/libs
./gradlew runAudit       # applies every mixin to 26.3 and exits; fails if a hook no longer fits
```
