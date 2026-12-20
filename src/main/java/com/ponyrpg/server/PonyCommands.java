package com.ponyrpg.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.RpgCapability;
import com.ponyrpg.data.Spell;
import com.ponyrpg.data.Stat;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /ponyrpg add <stat|all> [count]  — поднять уровень (креатив или OP), count по умолчанию 1
 * /ponyrpg max                          — все характеристики на предел расы (креатив или OP)
 * /ponyrpg setlevel <stat> <level> — задать уровень (креатив или OP)
 * /ponyrpg reset                        — сбросить персонажа (только OP)
 * Пределы расы соблюдаются (например, магия земного пони не выше 2).
 */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID)
public final class PonyCommands {
    private PonyCommands() {}

    /** Прокачка доступна в креативе или с правами оператора. */
    private static boolean canLevel(CommandSourceStack src) {
        ServerPlayer p = src.getPlayer();
        return p != null && (p.isCreative() || src.hasPermission(2));
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ponyrpg")
                .then(Commands.literal("add")
                        .requires(PonyCommands::canLevel)
                        .then(Commands.argument("stat", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (Stat s : Stat.values()) b.suggest(s.id);
                                    b.suggest("all");
                                    return b.buildFuture();
                                })
                                .executes(ctx -> add(ctx, 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, Balance.MAX_LEVEL))
                                        .executes(ctx -> add(ctx, IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("max")
                        .requires(PonyCommands::canLevel)
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            PlayerRpgData d = RpgCapability.get(p);
                            if (d == null || !d.created) {
                                ctx.getSource().sendFailure(Component.translatable("cmd.ponyrpg.fail"));
                                return 0;
                            }
                            for (Stat s : Stat.values()) raise(p, d, s, d.race.cap(s));
                            finish(p);
                            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.max"), false);
                            return 1;
                        }))
                .then(Commands.literal("setlevel")
                        .requires(PonyCommands::canLevel)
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
                                            raise(p, d, stat, IntegerArgumentType.getInteger(ctx, "level"));
                                            finish(p);
                                            int now = d.level(stat);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.setlevel", stat.displayName(), now), false);
                                            return 1;
                                        }))))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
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

    private static int add(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        PlayerRpgData d = RpgCapability.get(p);
        String id = StringArgumentType.getString(ctx, "stat");
        if (d == null || !d.created) {
            ctx.getSource().sendFailure(Component.translatable("cmd.ponyrpg.fail"));
            return 0;
        }
        if ("all".equalsIgnoreCase(id)) {
            for (Stat s : Stat.values()) raise(p, d, s, d.level(s) + count);
            finish(p);
            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.add_all", count), false);
            return 1;
        }
        Stat stat = Stat.byId(id);
        if (stat == null) {
            ctx.getSource().sendFailure(Component.translatable("cmd.ponyrpg.fail"));
            return 0;
        }
        int before = d.level(stat);
        raise(p, d, stat, before + count);
        finish(p);
        int after = d.level(stat);
        if (after == before) {
            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.add_maxed", stat.displayName(), d.race.cap(stat)), false);
        } else {
            ctx.getSource().sendSuccess(() -> Component.translatable("cmd.ponyrpg.add", stat.displayName(), after, after - before), false);
        }
        return 1;
    }

    /** Задаёт уровень (с обрезкой по пределу расы) и сообщает о новых заклинаниях. */
    private static void raise(ServerPlayer p, PlayerRpgData d, Stat stat, int level) {
        int before = d.level(stat);
        d.setLevel(stat, level);
        if (stat == Stat.MAGIC && d.race.canCast) {
            for (Spell sp : Spell.values()) {
                if (sp.requiredMagic > before && sp.requiredMagic <= d.level(stat)) {
                    p.sendSystemMessage(Component.translatable("msg.ponyrpg.spell_learned", sp.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
        }
    }

    private static void finish(ServerPlayer p) {
        ServerLogic.applyAttributes(p);
        ServerLogic.sync(p);
    }
}
