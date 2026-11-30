package com.quietcomforts.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.quietcomforts.client.feature.HideOwnEffectParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hide own effect particles: the one call where vanilla spawns status-effect particles on the client. */
@Mixin(LivingEntity.class)
abstract class LivingEntityEffectParticlesMixin {
	@WrapWithCondition(method = "tickEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean quietcomforts$showEffectParticle(Level level, ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd) {
		return !HideOwnEffectParticles.shouldHide((LivingEntity) (Object) this);
	}
}
