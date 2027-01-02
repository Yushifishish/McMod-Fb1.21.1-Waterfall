package com.yushifishish.waterfall;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.yushifishish.waterfall.network.DirtSyncPayload;
import com.yushifishish.waterfall.network.SkinTagsC2SPayload;
import com.yushifishish.waterfall.network.SkinTagsS2CPayload;
import com.yushifishish.waterfall.network.WetnessSyncPayload;
import com.yushifishish.waterfall.particle.WaterfallParticles;
import com.yushifishish.waterfall.server.WaterfallServer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Waterfall implements ModInitializer {
	public static final String MOD_ID = "waterfall";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playC2S().register(SkinTagsC2SPayload.TYPE, SkinTagsC2SPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WetnessSyncPayload.TYPE, WetnessSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DirtSyncPayload.TYPE, DirtSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkinTagsS2CPayload.TYPE, SkinTagsS2CPayload.CODEC);
		WaterfallParticles.register();
		WaterfallServer.init();
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
