package com.yushifishish.waterfall.server;

import com.yushifishish.waterfall.WaterfallConfig;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.body.PlayerBodyBoxes;
import com.yushifishish.waterfall.material.BlockStainCategory;
import com.yushifishish.waterfall.material.SkinTagLimits;
import com.yushifishish.waterfall.material.StainKind;
import com.yushifishish.waterfall.network.DirtSyncPayload;
import com.yushifishish.waterfall.network.SkinTagsC2SPayload;
import com.yushifishish.waterfall.network.SkinTagsS2CPayload;
import com.yushifishish.waterfall.network.WetnessSyncPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WaterfallServer {
	private static final WaterfallServer INSTANCE = new WaterfallServer();
	private static final byte[] ZERO_LEVELS = new byte[BodyPart.COUNT];

	private final Map<UUID, float[]> wetness = new HashMap<>();
	private final Map<UUID, float[]> dirt = new HashMap<>();
	private final SkinTagStore tagStore = new SkinTagStore();
	private MinecraftServer server;
	private int tickCounter;

	private WaterfallServer() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(INSTANCE::started);
		ServerLifecycleEvents.SERVER_STOPPING.register(INSTANCE::stopping);
		ServerTickEvents.END_SERVER_TICK.register(INSTANCE::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				INSTANCE.onJoin(handler.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				INSTANCE.onDisconnect(handler.getPlayer().getUUID()));
		ServerPlayNetworking.registerGlobalReceiver(SkinTagsC2SPayload.TYPE,
				(payload, context) -> context.server().execute(
						() -> INSTANCE.acceptTags(context.player(), payload)));
		WaterfallServerCommands.register();
	}

	private void started(MinecraftServer server) {
		this.server = server;
		this.tickCounter = 0;
		this.wetness.clear();
		this.dirt.clear();
		WaterfallConfig.load();
		BlockStainRegistry.load();
		this.tagStore.load();
	}

	private void stopping(MinecraftServer server) {
		this.tagStore.save();
		this.wetness.clear();
		this.dirt.clear();
		this.server = null;
	}

	private void tick(MinecraftServer server) {
		this.server = server;
		if (++this.tickCounter < 10) {
			return;
		}
		this.tickCounter = 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			this.updatePlayer(player);
		}
	}

	private void updatePlayer(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		float[] wetLevels = this.wetness.computeIfAbsent(player.getUUID(), ignored -> new float[BodyPart.COUNT]);
		float[] dirtLevels = this.dirt.computeIfAbsent(player.getUUID(),
				ignored -> new float[DirtSyncPayload.LEVEL_COUNT]);
		long wetBefore = pack(wetLevels);
		byte[] dirtBefore = toDirtBytes(dirtLevels);
		boolean[] water = waterContact(level, player);
		boolean raining = isRainingOn(level, player);
		boolean sunny = isSunnyOn(level, player);
		float elapsed = 0.5F;
		for (int i = 0; i < wetLevels.length; i++) {
			if (water[i]) {
				wetLevels[i] = Math.min(1.0F, wetLevels[i] + elapsed / WaterfallConfig.wetInWaterSeconds());
			} else if (raining) {
				wetLevels[i] = Math.min(1.0F, wetLevels[i] + elapsed / WaterfallConfig.wetInRainSeconds());
			} else if (sunny) {
				wetLevels[i] = Math.max(0.0F, wetLevels[i] - elapsed / WaterfallConfig.dryInSunSeconds());
			}
		}
		updateDirt(dirtLevels, BlockContact.scan(level, player), water, raining, elapsed);
		if (pack(wetLevels) != wetBefore) {
			this.broadcastWetness(player);
		}
		if (!Arrays.equals(dirtBefore, toDirtBytes(dirtLevels))) {
			this.broadcastDirt(player);
		}
	}

	private static void updateDirt(float[] dirt, int[] contact, boolean[] water, boolean raining, float elapsed) {
		int cleanerBit = BlockStainCategory.CLEANER.bit();
		for (int part = 0; part < BodyPart.COUNT; part++) {
			int bits = contact[part];
			for (StainKind kind : StainKind.values()) {
				int index = kind.indexFor(BodyPart.values()[part]);
				float value = dirt[index];
				if ((bits & (1 << kind.index())) != 0) {
					value += elapsed / WaterfallConfig.dirtInContactSeconds();
				}
				if (water[part]) {
					value -= elapsed / WaterfallConfig.dirtWashInWaterSeconds();
				}
				if (raining) {
					value -= elapsed / WaterfallConfig.dirtWashInRainSeconds();
				}
				if ((bits & cleanerBit) != 0 && value <= 0.5F) {
					value -= elapsed / WaterfallConfig.cleanerInContactSeconds();
				}
				dirt[index] = Math.max(0.0F, Math.min(1.0F, value));
			}
		}
	}

	private static boolean[] waterContact(ServerLevel level, ServerPlayer player) {
		AABB[] boxes = PlayerBodyBoxes.parts(player);
		boolean[] result = new boolean[BodyPart.COUNT];
		for (int i = 0; i < result.length; i++) {
			result[i] = touchesWater(level, boxes[i]);
		}
		return result;
	}

	private static boolean touchesWater(ServerLevel level, AABB box) {
		for (int ix = 0; ix < 3; ix++) {
			double x = box.minX + (box.maxX - box.minX) * (0.2 + 0.3 * ix);
			for (int iy = 0; iy < 5; iy++) {
				double y = box.minY + (box.maxY - box.minY) * (0.02 + 0.24 * iy);
				for (int iz = 0; iz < 3; iz++) {
					double z = box.minZ + (box.maxZ - box.minZ) * (0.2 + 0.3 * iz);
					if (isWaterAt(level, x, y, z)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean isWaterAt(ServerLevel level, double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		FluidState fluid = level.getFluidState(pos);
		if (fluid.isEmpty() || !fluid.is(FluidTags.WATER)) {
			return false;
		}
		double surface = pos.getY() + fluid.getHeight(level, pos);
		return y < surface - 0.0001;
	}

	private static boolean isRainingOn(ServerLevel level, ServerPlayer player) {
		if (!level.isRaining()) {
			return false;
		}
		BlockPos pos = player.blockPosition().above();
		return level.canSeeSky(pos)
				&& level.getBiome(pos).value().getPrecipitationAt(pos) == Biome.Precipitation.RAIN;
	}

	private static boolean isSunnyOn(ServerLevel level, ServerPlayer player) {
		if (!level.isDay() || level.isRaining() || !level.dimensionType().hasSkyLight()) {
			return false;
		}
		return level.canSeeSky(player.blockPosition().above());
	}

	private static byte[] toBytes(float[] levels) {
		if (levels == null) {
			return ZERO_LEVELS.clone();
		}
		byte[] result = new byte[BodyPart.COUNT];
		for (int i = 0; i < result.length; i++) {
			result[i] = (byte) Math.max(0, Math.min(255, Math.round(levels[i] * 255.0F)));
		}
		return result;
	}

	private static byte[] toDirtBytes(float[] levels) {
		if (levels == null) {
			return new byte[DirtSyncPayload.LEVEL_COUNT];
		}
		byte[] result = new byte[DirtSyncPayload.LEVEL_COUNT];
		for (int i = 0; i < result.length; i++) {
			result[i] = (byte) Math.max(0, Math.min(255, Math.round(levels[i] * 255.0F)));
		}
		return result;
	}

	private static long pack(float[] levels) {
		long packed = 0L;
		for (int i = 0; i < BodyPart.COUNT; i++) {
			int value = Math.max(0, Math.min(255, Math.round(levels[i] * 255.0F)));
			packed |= (long) value << (i * 8);
		}
		return packed;
	}

	private void onJoin(ServerPlayer joined) {
		if (this.server == null) {
			return;
		}
		this.wetness.putIfAbsent(joined.getUUID(), new float[BodyPart.COUNT]);
		this.dirt.putIfAbsent(joined.getUUID(), new float[DirtSyncPayload.LEVEL_COUNT]);
		List<ServerPlayer> online = new ArrayList<>(this.server.getPlayerList().getPlayers());
		boolean joinedIsListed = false;
		for (ServerPlayer player : online) {
			if (player.getUUID().equals(joined.getUUID())) {
				joinedIsListed = true;
				break;
			}
		}
		if (!joinedIsListed) {
			online.add(joined);
		}
		for (ServerPlayer player : online) {
			this.sendWetness(joined, player);
			this.sendDirt(joined, player);
			this.sendTags(joined, player.getUUID());
		}
		for (ServerPlayer player : online) {
			if (!player.getUUID().equals(joined.getUUID())) {
				this.sendWetness(player, joined);
				this.sendDirt(player, joined);
				this.sendTags(player, joined.getUUID());
			}
		}
	}

	private void onDisconnect(UUID uuid) {
		this.wetness.remove(uuid);
		this.dirt.remove(uuid);
		this.tagStore.forgetPending(uuid);
	}

	private void acceptTags(ServerPlayer player, SkinTagsC2SPayload payload) {
		SkinTagStore.Result result = this.tagStore.accept(player, payload);
		if (result == SkinTagStore.Result.INVALID) {
			this.sendTags(player, player.getUUID());
		} else if (result == SkinTagStore.Result.COMPLETE) {
			this.broadcastTags(player.getUUID());
		}
	}

	private void sendWetness(ServerPlayer target, ServerPlayer subject) {
		if (!ServerPlayNetworking.canSend(target, WetnessSyncPayload.TYPE)) {
			return;
		}
		float[] levels = this.wetness.get(subject.getUUID());
		ServerPlayNetworking.send(target, new WetnessSyncPayload(subject.getUUID(), toBytes(levels)));
	}

	private void broadcastWetness(ServerPlayer subject) {
		if (this.server == null) {
			return;
		}
		for (ServerPlayer target : this.server.getPlayerList().getPlayers()) {
			this.sendWetness(target, subject);
		}
	}

	private void sendDirt(ServerPlayer target, ServerPlayer subject) {
		if (!ServerPlayNetworking.canSend(target, DirtSyncPayload.TYPE)) {
			return;
		}
		float[] levels = this.dirt.get(subject.getUUID());
		ServerPlayNetworking.send(target, new DirtSyncPayload(subject.getUUID(), toDirtBytes(levels)));
	}

	private void broadcastDirt(ServerPlayer subject) {
		if (this.server == null) {
			return;
		}
		for (ServerPlayer target : this.server.getPlayerList().getPlayers()) {
			this.sendDirt(target, subject);
		}
	}

	private void sendTags(ServerPlayer target, UUID owner) {
		if (!ServerPlayNetworking.canSend(target, SkinTagsS2CPayload.TYPE)) {
			return;
		}
		SkinTagStore.TagSet set = this.tagStore.tagSet(owner);
		if (set == null) {
			ServerPlayNetworking.send(target, new SkinTagsS2CPayload(owner, 0, 0, 0,
					true, 0, 1, new int[0], new byte[0]));
			return;
		}
		int[] keys = set.pixels().keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
		int chunks = Math.max(1, (keys.length + SkinTagLimits.CHUNK_SIZE - 1) / SkinTagLimits.CHUNK_SIZE);
		for (int chunk = 0; chunk < chunks; chunk++) {
			int from = chunk * SkinTagLimits.CHUNK_SIZE;
			int to = Math.min(keys.length, from + SkinTagLimits.CHUNK_SIZE);
			int[] pixels = new int[to - from];
			byte[] roles = new byte[to - from];
			for (int i = from; i < to; i++) {
				pixels[i - from] = keys[i];
				roles[i - from] = set.pixels().get(keys[i]);
			}
			ServerPlayNetworking.send(target, new SkinTagsS2CPayload(owner, set.width(), set.height(),
					set.skinHash(), chunk == 0, chunk, chunks, pixels, roles));
		}
	}

	private void broadcastTags(UUID owner) {
		if (this.server == null) {
			return;
		}
		for (ServerPlayer target : this.server.getPlayerList().getPlayers()) {
			this.sendTags(target, owner);
		}
	}

	public static float[] levels(ServerPlayer player) {
		float[] levels = INSTANCE.wetness.get(player.getUUID());
		return levels == null ? new float[BodyPart.COUNT] : levels.clone();
	}

	public static float[] dirt(ServerPlayer player) {
		float[] levels = INSTANCE.dirt.get(player.getUUID());
		return levels == null ? new float[DirtSyncPayload.LEVEL_COUNT] : levels.clone();
	}

	public static void clearEffects(ServerPlayer player) {
		INSTANCE.wetness.put(player.getUUID(), new float[BodyPart.COUNT]);
		INSTANCE.dirt.put(player.getUUID(), new float[DirtSyncPayload.LEVEL_COUNT]);
		INSTANCE.broadcastWetness(player);
		INSTANCE.broadcastDirt(player);
	}

	public static void reloadConfig() {
		WaterfallConfig.load();
	}
}
