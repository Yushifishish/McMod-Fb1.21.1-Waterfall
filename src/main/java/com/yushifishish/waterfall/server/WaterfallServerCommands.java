package com.yushifishish.waterfall.server;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.yushifishish.waterfall.WaterfallConfig;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.material.StainKind;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class WaterfallServerCommands {
	private WaterfallServerCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("yushifishish-server")
					.then(withChildren(Commands.literal("waterfall"))));
			dispatcher.register(withChildren(Commands.literal("wf-s")));
		});
	}

	private static LiteralArgumentBuilder<CommandSourceStack> withChildren(
			LiteralArgumentBuilder<CommandSourceStack> node) {
		return node.executes(context -> help(context.getSource()))
				.then(Commands.literal("status")
						.executes(context -> statusSelf(context.getSource()))
						.then(Commands.argument("player", EntityArgument.player())
								.requires(source -> source.hasPermission(2))
								.executes(context -> status(context.getSource(),
										EntityArgument.getPlayer(context, "player")))))
				.then(Commands.literal("clear")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(context -> clear(context.getSource(),
										EntityArgument.getPlayer(context, "player")))))
				.then(Commands.literal("reload")
						.requires(source -> source.hasPermission(2))
						.executes(context -> reload(context.getSource())))
				.then(Commands.literal("help").executes(context -> help(context.getSource())))
				.then(Commands.literal("?").executes(context -> help(context.getSource())));
	}

	private static int statusSelf(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(Component.translatable("waterfall.command.player_only"));
			return 0;
		}
		return status(source, player);
	}

	private static int status(CommandSourceStack source, ServerPlayer player) {
		int[] percent = percentages(WaterfallServer.levels(player));
		source.sendSuccess(() -> Component.translatable("waterfall.command.status.header",
				player.getGameProfile().getName()).withStyle(ChatFormatting.AQUA), false);
		source.sendSuccess(() -> Component.translatable("waterfall.command.status.line",
				percent[0], percent[1], percent[2], percent[3], percent[4], percent[5])
				.withStyle(ChatFormatting.GRAY), false);
		int[] dirt = dirtPercentages(WaterfallServer.dirt(player));
		source.sendSuccess(() -> Component.translatable("waterfall.command.status.dirt",
				dirt[StainKind.DUST.index()], dirt[StainKind.MUD.index()], dirt[StainKind.SAND.index()],
				dirt[StainKind.SLIME.index()])
				.withStyle(ChatFormatting.GRAY), false);
		return 1;
	}

	private static int clear(CommandSourceStack source, ServerPlayer player) {
		WaterfallServer.clearEffects(player);
		source.sendSuccess(() -> Component.translatable("waterfall.command.cleared",
				player.getGameProfile().getName()), true);
		return 1;
	}

	private static int reload(CommandSourceStack source) {
		WaterfallServer.reloadConfig();
		source.sendSuccess(() -> Component.translatable("waterfall.command.reloaded",
				WaterfallConfig.wetInWaterSeconds(), WaterfallConfig.wetInRainSeconds(),
				WaterfallConfig.dryInSunSeconds()), true);
		return 1;
	}

	private static int help(CommandSourceStack source) {
		for (int i = 1; i <= 4; i++) {
			int line = i;
			source.sendSuccess(() -> Component.translatable("waterfall.command.server.help" + line)
					.withStyle(ChatFormatting.GRAY), false);
		}
		return 1;
	}

	private static int[] percentages(float[] levels) {
		int[] result = new int[levels.length];
		for (int i = 0; i < levels.length; i++) {
			result[i] = Math.round(Math.max(0.0F, Math.min(1.0F, levels[i])) * 100.0F);
		}
		return result;
	}

	private static int[] dirtPercentages(float[] levels) {
		int[] result = new int[StainKind.COUNT];
		for (BodyPart part : BodyPart.values()) {
			for (StainKind kind : StainKind.values()) {
				int value = Math.round(levels[kind.indexFor(part)] * 100.0F);
				result[kind.index()] = Math.max(result[kind.index()], value);
			}
		}
		return result;
	}
}
