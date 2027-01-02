package com.yushifishish.waterfall.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class WaterDropParticle extends TextureSheetParticle {
	private static final float BASE_ALPHA = 0.55F;

	private WaterDropParticle(ClientLevel level, double x, double y, double z,
							  double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
		// Use the 3-argument constructor. The 7-argument Particle constructor adds
		// a random horizontal launch velocity, which made drips fly sideways.
		super(level, x, y, z);
		this.xd = xSpeed;
		this.yd = ySpeed - 0.015;
		this.zd = zSpeed;
		this.lifetime = 16 + this.random.nextInt(9);
		this.gravity = 0.09F;
		this.hasPhysics = false;
		this.quadSize = 0.07F + this.random.nextFloat() * 0.03F;
		this.setColor(0.86F, 0.94F, 1.0F);
		this.setAlpha(BASE_ALPHA);
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.age >= this.lifetime - 4) {
			this.setAlpha(BASE_ALPHA * Math.max(0.0F, (this.lifetime - this.age) / 4.0F));
		}
	}

	@Override
	public float getQuadSize(float partialTick) {
		return this.quadSize;
	}

	@Override
	public int getLightColor(float partialTick) {
		return 0xF000F0;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public static final class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level,
									   double x, double y, double z,
									   double xSpeed, double ySpeed, double zSpeed) {
			return new WaterDropParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
		}
	}
}
