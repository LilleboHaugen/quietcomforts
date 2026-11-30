package com.quietcomforts.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RangedAttribute.class)
public interface RangedAttributeAccessor {
	@Mutable
	@Accessor("minValue")
	void quietcomforts$setMinValue(double value);

	@Mutable
	@Accessor("maxValue")
	void quietcomforts$setMaxValue(double value);
}
