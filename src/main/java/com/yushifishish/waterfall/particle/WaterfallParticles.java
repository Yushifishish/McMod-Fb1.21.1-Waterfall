package com.yushifishish.waterfall.particle;

import com.yushifishish.waterfall.Waterfall;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class WaterfallParticles {
	public static final SimpleParticleType WATER_DROP = FabricParticleTypes.simple(true);

	private WaterfallParticles() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.PARTICLE_TYPE, Waterfall.id("water_drop"), WATER_DROP);
	}
}
