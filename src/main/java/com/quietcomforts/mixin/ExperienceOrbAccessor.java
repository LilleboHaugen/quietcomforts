package com.quietcomforts.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ExperienceOrb.class)
public interface ExperienceOrbAccessor {
	@Accessor("count")
	int quietcomforts$getCount();

	@Accessor("count")
	void quietcomforts$setCount(int count);

	@Accessor("age")
	int quietcomforts$getAge();

	@Accessor("age")
	void quietcomforts$setAge(int age);

	@Invoker("setValue")
	void quietcomforts$setValue(int value);

	@Invoker("repairPlayerItems")
	int quietcomforts$repairPlayerItems(ServerPlayer player, int amount);
}
