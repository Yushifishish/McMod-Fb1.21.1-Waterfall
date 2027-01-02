package com.yushifishish.waterfall.mixin;

import com.yushifishish.waterfall.client.ClientWetness;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(
			method = "getRenderType(Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;",
			at = @At("RETURN"),
			cancellable = true)
	private void waterfall$useTranslucentWetBase(LivingEntity entity, boolean bodyVisible,
												  boolean translucent, boolean glowing,
												  CallbackInfoReturnable<RenderType> callback) {
		if (!bodyVisible || !(entity instanceof AbstractClientPlayer player)) {
			return;
		}
		if (ClientWetness.maxLevel(player.getUUID()) <= 0) {
			return;
		}
		if (com.yushifishish.waterfall.client.WaterfallClientConfig.clothesTransparencyPercent <= 0) {
			return;
		}
		ResourceLocation wet = WetTextureManager.textureFor(player.getUUID());
		if (wet != null) {
			WetTextureManager.logTranslucentBaseUse(player.getUUID());
			callback.setReturnValue(RenderType.entityTranslucent(wet));
		}
	}
}
