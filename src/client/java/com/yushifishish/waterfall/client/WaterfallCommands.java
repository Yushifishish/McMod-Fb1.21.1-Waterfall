package com.yushifishish.waterfall.client;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.yushifishish.waterfall.material.StainKind;
import com.yushifishish.waterfall.client.ui.WaterfallScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class WaterfallCommands {
	private WaterfallCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommandManager.literal("yushifishish")
					.then(withChildren(ClientCommandManager.literal("waterfall"))));
			dispatcher.register(withChildren(ClientCommandManager.literal("wf")));
		});
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> withChildren(
			LiteralArgumentBuilder<FabricClientCommandSource> node) {
		return node.executes(context -> help(context.getSource()))
				.then(ClientCommandManager.literal("menu")
						.executes(context -> {
							WaterfallClient.openScreen(WaterfallScreen.TAB_SETTINGS);
							return 1;
						}))
				.then(ClientCommandManager.literal("skin")
						.executes(context -> {
							WaterfallClient.openScreen(WaterfallScreen.TAB_EDITOR);
							return 1;
						}))
				.then(ClientCommandManager.literal("status")
						.executes(context -> status(context.getSource())))
				.then(ClientCommandManager.literal("help")
						.executes(context -> help(context.getSource())))
				.then(ClientCommandManager.literal("?")
						.executes(context -> help(context.getSource())));
	}

	private static int status(FabricClientCommandSource source) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null
				|| (ClientWetness.get(minecraft.player.getUUID()) == null
				&& ClientDirt.get(minecraft.player.getUUID()) == null)) {
			source.sendFeedback(Component.translatable("waterfall.command.status.none")
					.withStyle(ChatFormatting.GRAY));
			return 0;
		}
		int[] percent = ClientWetness.percentages(minecraft.player.getUUID());
		source.sendFeedback(Component.translatable("waterfall.command.status.header",
				minecraft.player.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
		source.sendFeedback(Component.translatable("waterfall.command.status.line",
				percent[0], percent[1], percent[2], percent[3], percent[4], percent[5])
				.withStyle(ChatFormatting.GRAY));
		int[] dirt = ClientDirt.maxPercentages(minecraft.player.getUUID());
		source.sendFeedback(Component.translatable("waterfall.command.status.dirt",
				dirt[StainKind.DUST.index()], dirt[StainKind.MUD.index()], dirt[StainKind.SAND.index()],
				dirt[StainKind.SLIME.index()])
				.withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static int help(FabricClientCommandSource source) {
		for (int i = 1; i <= 4; i++) {
			source.sendFeedback(Component.translatable("waterfall.command.client.help" + i)
					.withStyle(ChatFormatting.GRAY));
		}
		return 1;
	}
}
