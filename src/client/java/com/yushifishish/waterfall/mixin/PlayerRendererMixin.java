package com.yushifishish.waterfall.mixin;

import com.yushifishish.waterfall.client.skin.WetTextureManager;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	@Inject(
			method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("HEAD"),
			cancellable = true)
	private void waterfall$useWetTexture(AbstractClientPlayer player,
										 CallbackInfoReturnable<ResourceLocation> callback) {
		ResourceLocation texture = WetTextureManager.textureFor(player.getUUID());
		if (texture != null) {
			callback.setReturnValue(texture);
		}
	}

	@Redirect(
			method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/player/AbstractClientPlayer;getSkin()Lnet/minecraft/client/resources/PlayerSkin;"))
	private PlayerSkin waterfall$useWetHandTexture(AbstractClientPlayer player) {
		PlayerSkin original = player.getSkin();
		ResourceLocation wetTexture = WetTextureManager.textureFor(player.getUUID());
		if (wetTexture == null) {
			return original;
		}
		return new PlayerSkin(wetTexture, original.textureUrl(), original.capeTexture(),
				original.elytraTexture(), original.model(), original.secure());
	}
}

