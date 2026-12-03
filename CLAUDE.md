# Quiet Comforts

Fabric mod for Minecraft 1.21.1 (Java 21, Fabric API 0.116.18+1.21.1, Mojang mappings, MixinExtras, YACL + Mod Menu
for settings).
This is the `mc/1.21.1` branch, a backport of `main` (26.3). Port fixes between the branches by hand or cherry-pick.
Small comforts, gameplay tweaks, and fixes/performance features, all off by default.
Mod id `quietcomforts`, package `com.quietcomforts`.

## Rules
- Our own mod: don't copy other mods' names, wording, commands, translations or data formats. English only.
- Settings stay simple: an on/off switch and at most ~3 options per feature.
- A feature that's off does no work and saves no data.
- Propose before building large or visual features. Don't commit unless asked.

## Layout
- `src/main/java/com/quietcomforts/`: `QuietComforts` (init), `config/` (QcConfig = all settings, ConfigManager),
  `feature/` (logic, one class per feature), `mixin/` (hooks that call into features), `util/`.
- `src/client/java/com/quietcomforts/client/`: client init, `config/ConfigScreen` (YACL), client `feature/`, `mixin/`.
- Mixins are registered in `quietcomforts.mixins.json` / `quietcomforts.client.mixins.json`.
- Text: `src/main/resources/assets/quietcomforts/lang/en_us.json`. `docs/` is history; skip it.

## Features
The settings screen has three tabs: **Comforts** (conveniences that don't change game balance), **Tweaks** (small
gameplay changes) and **Fixes & Performance** (vanilla annoyances, lag, limits). Put a new feature in the tab that fits.

| Feature | Tab | Config field | Files |
|---|---|---|---|
| Sturdy Farmland | Tweaks | `sturdyFarmland` | mixin/FarmlandBlockMixin (targets `FarmBlock`) |
| Easy Harvest | Comforts | `easyHarvest` | feature/EasyHarvest, tags in `data/quietcomforts/tags/*/easy_harvest/` |
| Rain Boosts Growth | Tweaks | `rainBoost` | feature/RainBoost, mixin/rain/* |
| Quick Leaf Decay | Comforts | `quickLeafDecay` | feature/QuickLeafDecay, mixin/ServerLevelMixin |
| Portal Memory | Fixes | `portalMemory` | feature/PortalMemory, mixin/NetherPortalBlockMixin |
| Cozy Campfires | Tweaks | `cozyCampfires` | feature/CozyCampfires |
| Tidy Despawning | Fixes | `tidyDespawning` | feature/despawn/*, mixin/MobMixin (+ spawner, enderman, ArmorItemMixin) |
| Merge XP Orbs | Fixes | `mergeXpOrbs` | feature/XpOrbMerging, mixin/ExperienceOrbMixin |
| Higher Attribute Limits | Fixes | `attributeLimits` | feature/HigherAttributeLimits |
| Hand Restock | Comforts | `handRestock` | feature/HandRestock, mixin/ServerGamePacketListenerImplMixin, ServerPlayerMixin |
| Durability in Tooltips | Comforts | `durabilityTooltips` | client feature/DurabilityTooltips |
| Swing Through Grass | Comforts | `swingThroughGrass` | client feature/SwingThroughGrass, client mixin/GameRendererMixin |
| Skip Experimental Warning | Fixes | `skipExperimentalWarning` | client mixin/CreateWorldScreenMixin, WorldOpenFlowsMixin |
| Seamless Item Models (1.21.1 only) | Fixes | `seamlessItemModels` | client feature/SeamlessItemModels, client mixin/ItemModelGeneratorMixin |
| Hide Own Effect Particles | Comforts | `hideOwnEffectParticles` | client feature/HideOwnEffectParticles |
| Inventory Sorting | Comforts | `inventorySorting` | feature/InventorySorting (server checks + moves), client feature/InventorySortingClient (key, order), ContainerButtons, client mixin/AbstractContainerScreenMixin |
| Trash Can | Comforts | `trashCan` | feature/TrashCan (server moves, in-memory can), mixin/ServerPlayerMixin (screen close), client feature/TrashCanClient, ContainerButtons, client mixin/AbstractContainerScreenMixin, tag `cannot_trash` |

## Adding a feature
1. Check vanilla code before hooking it: `scripts/mc-src.sh` unpacks sources to `build/mc-src/{common,client}`;
   grep there. For library jars use `javap`.
2. Add the setting to `QcConfig`, guard it in `ConfigManager.sanitize`, add it to its tab in `ConfigScreen`,
   update `README.md`, and add lang keys
   `quietcomforts.feature.<id>(.desc)` / `quietcomforts.option.<id>.<key>(.desc)`.
3. Logic in `feature/`, hooks in `mixin/`, `init()` called from the entrypoint, mixin registered in its json.
4. Read settings via `ConfigManager.get()` each time. Prefer MixinExtras injectors; mixin handlers are named
   `quietcomforts$...`. Per-entity data uses Fabric attachments.

## 1.21.1 names (vs. 26.3 on main)
`ResourceLocation` (not `Identifier`), `CompoundTag` NBT, `GuiGraphics` + `render`/`renderWidget`,
`ServerTickEvents.END_WORLD_TICK`, `ServerWorldEvents`, `ServerEntityWorldChangeEvents`, `KeyBindingHelper`,
`PayloadTypeRegistry.playC2S()`, `MobSpawnType`, `DimensionTransition`, `EnderMan`, `FarmBlock`, `Inventory.selected`.
Vanilla attribute ids carry a prefix (`minecraft:generic.max_health`).

## Build and test
```bash
./gradlew build -q --console=plain 2>&1 | grep -E 'error:' -A2
./gradlew runAudit --console=plain 2>&1 | grep -E 'audit passed|Error|Exception' | head
./gradlew runAuditServer --console=plain 2>&1 | grep -E 'audit passed|Error|Exception' | head
```
`runAudit` (client) and `runAuditServer` (dedicated server) apply every mixin and exit; all three must pass.
Ids that are saved or sent (attachments, packets, tags, config field names) are frozen since 1.0.0; renaming a
config field means bumping `QcConfig.CURRENT_VERSION` and migrating in `ConfigManager.sanitize`. Note changes in
`CHANGELOG.md`. To test in game, run `./gradlew runClient`, or bump `version` in `gradle.properties` (keep the
`+1.21.1` suffix) and copy `build/libs/quietcomforts-<version>.jar` into a 1.21.1 Fabric profile's `mods` folder.
The jars for 26.3 profiles come from `main`.
