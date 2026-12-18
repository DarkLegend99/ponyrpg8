package com.ponyrpg.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.RpgCapability;
import com.ponyrpg.data.Stat;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /ponyrpg setlevel &lt;stat&gt; &lt;level&gt;  — задать уровень себе (для теста)
 * /ponyrpg reset                          — сбросить персонажа (редактор откроется снова)
 */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID)
public final class PonyCommands {
    private PonyCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ponyrpg")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("setlevel")
                        .then(Commands.argument("stat", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (Stat s : Stat.values()) b.suggest(s.id);
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, Balance.MAX_LEVEL))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            Stat stat = Stat.byId(StringArgumentType.getString(ctx, "stat"));
                                            PlayerRpgData d = RpgCapability.get(p);
                                            if (stat == null || d == null || !d.created) {
                                                ctx.getSource().sendFailure(Component.translatable("cmd.ponyrpg.fail"));
                                                return 0;
                                            }
                                            d.setLevel(stat, IntegerArgumentType.getInteger(ctx, "level"));
                                            ServerLogic.applyAttributes(p);
                                            ServerLogic.sync(p);
                                            int now = d.level(stat);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.setlevel", stat.displayName(), now), false);
                                            return 1;
                                        }))))
                .then(Commands.literal("reset")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            PlayerRpgData d = RpgCapability.get(p);
                            if (d == null) return 0;
                            FormEffects.clear(p, d);
                            d.resetCharacter();
                            ServerLogic.applyAttributes(p);
                            p.refreshDimensions();
                            ServerLogic.sync(p);
                            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.reset"), false);
                            return 1;
                        })));
    }
}
