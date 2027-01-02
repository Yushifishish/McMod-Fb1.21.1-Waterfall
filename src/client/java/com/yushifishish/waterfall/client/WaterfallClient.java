package com.yushifishish.waterfall.client;

import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.client.particle.WaterDropParticle;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import com.yushifishish.waterfall.client.ui.WaterfallScreen;
import com.yushifishish.waterfall.network.DirtSyncPayload;
import com.yushifishish.waterfall.network.SkinTagsS2CPayload;
import com.yushifishish.waterfall.network.WetnessSyncPayload;
import com.yushifishish.waterfall.particle.WaterfallParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.List;
import java.util.Random;

public class WaterfallClient implements ClientModInitializer {
	private static final Random RANDOM = new Random();
	private static final int PARTICLE_MIN_WETNESS = 80;
	private static int pendingTab = -1;
	private static int particleTicks;

	public static void openScreen(int tab) {
		pendingTab = tab;
	}

	@Override
	public void onInitializeClient() {
		WaterfallClientConfig.load();
		WaterfallCommands.register();

		ClientPlayNetworking.registerGlobalReceiver(WetnessSyncPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> ClientWetness.put(payload.player(), payload.levels())));
		ClientPlayNetworking.registerGlobalReceiver(DirtSyncPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> ClientDirt.put(payload.player(), payload.levels())));
		ClientPlayNetworking.registerGlobalReceiver(SkinTagsS2CPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> ClientSkinTags.receive(payload)));
		ParticleFactoryRegistry.getInstance().register(WaterfallParticles.WATER_DROP,
				sprites -> new WaterDropParticle.Provider(sprites));

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> clearClientState());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearClientState());
		ClientTickEvents.END_CLIENT_TICK.register(WaterfallClient::tick);
	}

	private static void clearClientState() {
		ClientWetness.clear();
		ClientDirt.clear();
		ClientSkinTags.clear();
		WetTextureManager.clear();
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			WetTextureManager.clear();
			return;
		}
		if (pendingTab >= 0) {
			int tab = pendingTab;
			pendingTab = -1;
			try {
				minecraft.setScreen(new WaterfallScreen(null, tab));
			} catch (Throwable throwable) {
				Waterfall.LOGGER.error("Could not open Waterfall screen", throwable);
			}
		}
		WetTextureManager.tick(minecraft);
		if (WaterfallClientConfig.particles) {
			tickParticles(minecraft);
		}
	}

	private static void tickParticles(Minecraft minecraft) {
		if (++particleTicks % 2 != 0) {
			return;
		}
		ClientLevel level = minecraft.level;
		AbstractClientPlayer self = minecraft.player;
		if (level == null || self == null) {
			return;
		}
		List<AbstractClientPlayer> players = level.players();
		for (AbstractClientPlayer player : players) {
			if (player.isInWater() || player.isSpectator()) {
				continue;
			}
			double dx = player.getX() - self.getX();
			double dy = player.getY() - self.getY();
			double dz = player.getZ() - self.getZ();
			if (dx * dx + dy * dy + dz * dz > 24.0 * 24.0) {
				continue;
			}
			if (RANDOM.nextFloat() > 0.35F) {
				continue;
			}
			BodyPart part = chooseWetPart(ClientWetness.get(player.getUUID()));
			if (part == null) {
				continue;
			}
			if (part == BodyPart.HEAD) {
				spawnFaceDrop(level, player);
			} else {
				spawnBodyDrop(level, player, part);
			}
		}
	}

	private static BodyPart chooseWetPart(byte[] levels) {
		if (levels == null) {
			return null;
		}
		int total = 0;
		for (BodyPart part : BodyPart.values()) {
			int level = levels[part.index()] & 0xFF;
			if (level >= PARTICLE_MIN_WETNESS) {
				total += level;
			}
		}
		if (total <= 0) {
			return null;
		}
		int pick = RANDOM.nextInt(total);
		for (BodyPart part : BodyPart.values()) {
			int level = levels[part.index()] & 0xFF;
			if (level < PARTICLE_MIN_WETNESS) {
				continue;
			}
			if (pick < level) {
				return part;
			}
			pick -= level;
		}
		return null;
	}

	private static void spawnFaceDrop(ClientLevel level, AbstractClientPlayer player) {
		var eye = player.getEyePosition(1.0F);
		var look = player.getViewVector(1.0F);
		double yaw = Math.toRadians(player.getYRot());
		double rightX = -Math.cos(yaw);
		double rightZ = -Math.sin(yaw);
		double side = (RANDOM.nextDouble() - 0.5) * 0.26;
		double x = eye.x + look.x * 0.25 + rightX * side;
		double y = eye.y + look.y * 0.25 + (RANDOM.nextDouble() - 0.5) * 0.22;
		double z = eye.z + look.z * 0.25 + rightZ * side;
		level.addParticle(WaterfallParticles.WATER_DROP, x, y, z, 0.0, 0.0, 0.0);
	}

	private static void spawnBodyDrop(ClientLevel level, AbstractClientPlayer player, BodyPart part) {
		double localX;
		double localY;
		double localZ;
		switch (part) {
			case TORSO -> {
				localX = (RANDOM.nextDouble() - 0.5) * 0.40;
				localY = 0.95 + RANDOM.nextDouble() * 0.38;
				localZ = 0.15;
			}
			case LEFT_ARM, RIGHT_ARM -> {
				double side = part == BodyPart.LEFT_ARM ? -1.0 : 1.0;
				localX = side * 0.36 + (RANDOM.nextDouble() - 0.5) * 0.06;
				localY = 0.92 + RANDOM.nextDouble() * 0.38;
				localZ = (RANDOM.nextDouble() - 0.5) * 0.18;
			}
			case LEFT_LEG, RIGHT_LEG -> {
				double side = part == BodyPart.LEFT_LEG ? -1.0 : 1.0;
				localX = side * 0.11 + (RANDOM.nextDouble() - 0.5) * 0.05;
				localY = 0.08 + RANDOM.nextDouble() * 0.58;
				localZ = (RANDOM.nextDouble() - 0.5) * 0.16;
			}
			default -> {
				return;
			}
		}
		double yaw = Math.toRadians(player.getYRot());
		double forwardX = -Math.sin(yaw);
		double forwardZ = Math.cos(yaw);
		double rightX = -Math.cos(yaw);
		double rightZ = -Math.sin(yaw);
		double x = player.getX() + rightX * localX + forwardX * localZ;
		double y = player.getY() + localY - (player.isCrouching() ? 0.25 : 0.0);
		double z = player.getZ() + rightZ * localX + forwardZ * localZ;
		level.addParticle(WaterfallParticles.WATER_DROP, x, y, z, 0.0, 0.0, 0.0);
	}
}
