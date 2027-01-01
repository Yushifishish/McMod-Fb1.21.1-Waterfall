package com.yushifishish.waterfall.client;

import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import com.yushifishish.waterfall.client.ui.WaterfallScreen;
import com.yushifishish.waterfall.network.DirtSyncPayload;
import com.yushifishish.waterfall.network.SkinTagsS2CPayload;
import com.yushifishish.waterfall.network.WetnessSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;

import java.util.List;
import java.util.Random;

public class WaterfallClient implements ClientModInitializer {
	private static final Random RANDOM = new Random();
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
			if (ClientWetness.maxLevel(player.getUUID()) < 100) {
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
			double x = player.getX() + (RANDOM.nextDouble() - 0.5) * player.getBbWidth() * 0.7;
			double y = player.getY() + player.getBbHeight() * (0.35 + RANDOM.nextDouble() * 0.6);
			double z = player.getZ() + (RANDOM.nextDouble() - 0.5) * player.getBbWidth() * 0.7;
			level.addParticle(ParticleTypes.DRIPPING_WATER, x, y, z, 0.0, 0.0, 0.0);
		}
	}
}
