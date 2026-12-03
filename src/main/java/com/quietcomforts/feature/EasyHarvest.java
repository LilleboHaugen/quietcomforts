package com.quietcomforts.feature;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import com.quietcomforts.mixin.CropBlockAccessor;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Easy Harvest: right-click a ripe crop to harvest and replant it; sugar cane and cactus are cut above the bottom
 * block. Better hoes harvest an area. The harvest is shown to everyone (break particles, sounds and a game event for
 * sculk sensors), and protection mods can refuse it through Fabric's block-break event.
 *
 * <p>The client only predicts the harvest (arm swing) from its own copy of the config; the server decides.
 *
 * <p>In creative mode a harvest drops nothing and leaves no stats or tool wear, like breaking a block there, but still
 * replants.
 *
 * <p>Tags (data packs can extend them): {@code quietcomforts:easy_harvest/never_harvest} blocks that are never harvested,
 * {@code .../hoe_never_required}, {@code .../no_area} (only harvested one at a time), and the hoe tiers
 * {@code .../low_tier_hoes}, {@code .../mid_tier_hoes}, {@code .../high_tier_hoes}.
 */
public final class EasyHarvest {
	public static final TagKey<Block> NEVER_HARVEST = blockTag("never_harvest");
	public static final TagKey<Block> HOE_NEVER_REQUIRED = blockTag("hoe_never_required");
	public static final TagKey<Block> NO_AREA = blockTag("no_area");
	public static final TagKey<Item> LOW_TIER_HOES = itemTag("low_tier_hoes");
	public static final TagKey<Item> MID_TIER_HOES = itemTag("mid_tier_hoes");
	public static final TagKey<Item> HIGH_TIER_HOES = itemTag("high_tier_hoes");

	/** A little more than breaking a block by hand (0.005), since a harvest also replants. */
	private static final float EXHAUSTION = 0.008F;

	private EasyHarvest() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register(EasyHarvest::onUseBlock);
	}

	private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		QcConfig.EasyHarvest config = ConfigManager.get().easyHarvest;
		if (!config.enabled || hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		ItemStack held = player.getItemInHand(hand);
		if (!isHarvestable(state) || isRestricted(player, level, pos) || !canHarvestWith(state, held, config)) {
			return InteractionResult.PASS;
		}
		if (isReplantable(state)) {
			if (level instanceof ServerLevel serverLevel) {
				if (!harvestCrop(serverLevel, player, hand, pos, state)) {
					return InteractionResult.FAIL;
				}
				if (config.hoeArea && isHoe(held) && !state.is(NO_AREA)) {
					harvestArea(serverLevel, player, hand, pos, held, config);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return harvestTallPlant(level, player, hand, hit, state, held);
	}

	private static boolean canHarvestWith(BlockState state, ItemStack held, QcConfig.EasyHarvest config) {
		return !state.is(NEVER_HARVEST) && (!config.requireHoe || state.is(HOE_NEVER_REQUIRED) || isHoe(held));
	}

	/** Adventure-mode players (and anyone else who can't break the block) can't harvest it. */
	private static boolean isRestricted(Player player, Level level, BlockPos pos) {
		GameType gameType;
		if (player instanceof ServerPlayer serverPlayer) {
			gameType = serverPlayer.gameMode.getGameModeForPlayer();
		} else {
			// The client's guess; the server checks again with the real game mode.
			gameType = player.isCreative() ? GameType.CREATIVE : player.getAbilities().mayBuild ? GameType.SURVIVAL : GameType.ADVENTURE;
		}
		return player.blockActionRestricted(level, pos, gameType);
	}

	/** Low tier: plus shape. Mid tier: 3×3. High tier: diamond shape two blocks out. */
	private static void harvestArea(ServerLevel level, Player player, InteractionHand hand, BlockPos center, ItemStack hoe, QcConfig.EasyHarvest config) {
		int radius;
		boolean diamond;
		if (hoe.is(HIGH_TIER_HOES)) {
			radius = 2;
			diamond = true;
		} else if (hoe.is(MID_TIER_HOES)) {
			radius = 1;
			diamond = false;
		} else if (hoe.is(LOW_TIER_HOES)) {
			radius = 1;
			diamond = true;
		} else {
			return;
		}
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				if ((x != 0 || z != 0) && (!diamond || Math.abs(x) + Math.abs(z) <= radius)
					&& !harvestNeighbour(level, player, hand, center.offset(x, 0, z), config)) {
					return;
				}
			}
		}
	}

	/** Harvests one neighbour if it's ready. Returns false once the hoe is gone, to stop the area harvest. */
	private static boolean harvestNeighbour(ServerLevel level, Player player, InteractionHand hand, BlockPos pos, QcConfig.EasyHarvest config) {
		ItemStack held = player.getItemInHand(hand);
		if (!isHoe(held)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (isReplantable(state) && isMature(state) && !state.is(NO_AREA) && !isRestricted(player, level, pos) && canHarvestWith(state, held, config)) {
			harvestCrop(level, player, hand, pos, state);
		}
		return true;
	}

	/** Harvests and replants one crop. Returns false if a protection mod refused. */
	private static boolean harvestCrop(ServerLevel level, Player player, InteractionHand hand, BlockPos pos, BlockState state) {
		if (!level.mayInteract(player, pos) || !allowBreak(level, player, pos, state)) {
			return false;
		}
		ItemStack tool = player.getItemInHand(hand);
		// Creative drops nothing, as when breaking a block there, but the crop is still replanted.
		boolean seedKept = player.isCreative() || dropLoot(level, player, pos, state, tool, true);
		level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
		level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
		if (seedKept) {
			BlockState replanted = replantState(state);
			level.setBlockAndUpdate(pos, replanted);
			level.playSound(null, pos, state.getBlock() instanceof NetherWartBlock ? SoundEvents.NETHER_WART_PLANTED : SoundEvents.CROP_PLANTED,
				SoundSource.BLOCKS, 1.0F, 1.0F);
			level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
			player.awardStat(Stats.ITEM_USED.get(replanted.getBlock().asItem()));
		} else {
			level.removeBlock(pos, false); // no seed dropped to replant with
		}
		finish(level, player, hand, pos, state, tool);
		return true;
	}

	private static InteractionResult harvestTallPlant(Level level, Player player, InteractionHand hand, BlockHitResult hit, BlockState state, ItemStack held) {
		Block plant = state.getBlock() instanceof SugarCaneBlock ? Blocks.SUGAR_CANE : Blocks.CACTUS;
		Item plantItem = plant == Blocks.SUGAR_CANE ? Items.SUGAR_CANE : Items.CACTUS;
		if (hit.getDirection() == Direction.UP && held.is(plantItem)) {
			return InteractionResult.PASS; // let the player place more on top
		}
		BlockPos bottom = hit.getBlockPos();
		while (level.getBlockState(bottom.below()).is(plant)) {
			bottom = bottom.below();
		}
		BlockPos cut = bottom.above();
		if (!level.getBlockState(cut).is(plant)) {
			return InteractionResult.PASS; // only one block tall
		}
		if (level instanceof ServerLevel serverLevel) {
			BlockState cutState = serverLevel.getBlockState(cut);
			if (isRestricted(player, level, cut) || !serverLevel.mayInteract(player, cut) || !allowBreak(serverLevel, player, cut, cutState)) {
				return InteractionResult.FAIL;
			}
			ItemStack tool = player.getItemInHand(hand);
			if (!player.isCreative()) {
				dropLoot(serverLevel, player, cut, cutState, tool, false);
			}
			serverLevel.destroyBlock(cut, false, player);
			finish(serverLevel, player, hand, cut, cutState, tool);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * Stats, hoe durability, a little hunger and Fabric's after-break event, shared by every harvest. In creative only
	 * the event fires, as when vanilla breaks a block there.
	 */
	private static void finish(ServerLevel level, Player player, InteractionHand hand, BlockPos pos, BlockState state, ItemStack tool) {
		if (!player.isCreative()) {
			player.awardStat(Stats.BLOCK_MINED.get(state.getBlock()));
			if (!tool.isEmpty()) {
				player.awardStat(Stats.ITEM_USED.get(tool.getItem()));
			}
			if (isHoe(tool)) {
				tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
			}
			player.causeFoodExhaustion(EXHAUSTION);
		}
		BlockEntity blockEntity = level.getBlockEntity(pos);
		PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, pos, state, blockEntity);
	}

	/** Lets claim/protection mods veto the harvest through Fabric's normal block-break event. */
	private static boolean allowBreak(ServerLevel level, Player player, BlockPos pos, BlockState state) {
		BlockEntity blockEntity = level.getBlockEntity(pos);
		if (PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, blockEntity)) {
			return true;
		}
		PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(level, player, pos, state, blockEntity);
		return false;
	}

	/**
	 * Drops the block's loot (Fortune applies from the held item), keeping one seed back for replanting when asked.
	 * Returns whether a seed was kept.
	 */
	private static boolean dropLoot(ServerLevel level, Player player, BlockPos pos, BlockState state, ItemStack tool, boolean keepSeed) {
		Item seed = state.getBlock().getCloneItemStack(level, pos, state).getItem();
		boolean seedKept = !keepSeed;
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, tool);
		for (ItemStack drop : drops) {
			if (!seedKept && drop.is(seed)) {
				drop.shrink(1);
				seedKept = true;
			}
			Block.popResource(level, pos, drop);
		}
		state.spawnAfterBreak(level, pos, tool, true);
		return seedKept;
	}

	private static boolean isHarvestable(BlockState state) {
		if (isReplantable(state)) {
			return isMature(state);
		}
		return state.getBlock() instanceof SugarCaneBlock || state.getBlock() instanceof CactusBlock;
	}

	private static boolean isReplantable(BlockState state) {
		Block block = state.getBlock();
		return block instanceof CropBlock || block instanceof CocoaBlock || block instanceof NetherWartBlock;
	}

	private static boolean isMature(BlockState state) {
		Block block = state.getBlock();
		if (block instanceof CropBlock crop) {
			return crop.isMaxAge(state);
		}
		if (block instanceof CocoaBlock) {
			return state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE;
		}
		return block instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
	}

	/** Sets only the age, so any other properties a crop has (including modded ones) survive the replant. */
	private static BlockState replantState(BlockState state) {
		Block block = state.getBlock();
		if (block instanceof CropBlock crop) {
			return state.setValue(((CropBlockAccessor) crop).quietcomforts$getAgeProperty(), 0);
		}
		if (block instanceof CocoaBlock) {
			return state.setValue(CocoaBlock.AGE, 0);
		}
		return state.setValue(NetherWartBlock.AGE, 0);
	}

	private static boolean isHoe(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (stack.is(ItemTags.HOES) || stack.is(LOW_TIER_HOES) || stack.is(MID_TIER_HOES) || stack.is(HIGH_TIER_HOES)) {
			return true;
		}
		return stack.getItem() instanceof HoeItem;
	}

	private static TagKey<Block> blockTag(String name) {
		return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "easy_harvest/" + name));
	}

	private static TagKey<Item> itemTag(String name) {
		return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "easy_harvest/" + name));
	}
}
