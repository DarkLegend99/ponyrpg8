package com.ponyrpg.server;

import com.ponyrpg.data.Balance;
import com.ponyrpg.data.DialogOption;
import com.ponyrpg.data.FormRegistry;
import com.ponyrpg.data.FormTraits;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.RpgCapability;
import com.ponyrpg.data.SeenPlayers;
import com.ponyrpg.data.Spell;
import com.ponyrpg.data.Stat;
import com.ponyrpg.data.WitchPotions;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Серверная логика: создание персонажа, опыт, синхронизация, формы, диалоги. */
public final class ServerLogic {
    private ServerLogic() {}

    private static final UUID ATTACK_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0001");
    private static final UUID SPRINT_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0002");
    private static final UUID RACE_HEALTH_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0003");
    private static final UUID FORM_HEALTH_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0004");
    private static final UUID FORM_SPEED_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0005");
    private static final UUID FORM_ATTACK_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0006");
    private static final Map<String, Long> DIALOG_COOLDOWNS = new HashMap<>();

    // ------------------------------------------------------------------ синхронизация
    public static void sync(ServerPlayer p) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null) return;
        Net.sendToTrackingAndSelf(p, new Packets.SyncPlayer(p.getUUID(), d.save(true)));
    }

    public static void syncTo(ServerPlayer target, ServerPlayer receiver) {
        PlayerRpgData d = RpgCapability.get(target);
        if (d == null) return;
        Net.sendTo(receiver, new Packets.SyncPlayer(target.getUUID(), d.save(true)));
    }

    public static void sendSeenPlayers(ServerPlayer receiver) {
        SeenPlayers sp = SeenPlayers.get(receiver.server);
        Net.sendTo(receiver, new Packets.SeenPlayersMsg(new java.util.LinkedHashMap<>(sp.players)));
    }

    // ------------------------------------------------------------------ атрибуты
    public static void applyAttributes(ServerPlayer p) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null) return;
        FormTraits.Traits t = FormEffects.traitsOf(d);

        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) {
            atk.removeModifier(ATTACK_UUID);
            atk.removeModifier(FORM_ATTACK_UUID);
            if (d.created) {
                double bonus = Balance.attackBonus(d.level(Stat.STRENGTH));
                if (bonus > 0) {
                    atk.addTransientModifier(new AttributeModifier(ATTACK_UUID, "ponyrpg_strength", bonus, AttributeModifier.Operation.ADDITION));
                }
                if (t.attackBonus() > 0) {
                    atk.addTransientModifier(new AttributeModifier(FORM_ATTACK_UUID, "ponyrpg_form_attack", t.attackBonus(), AttributeModifier.Operation.ADDITION));
                }
            }
        }

        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(RACE_HEALTH_UUID);
            hp.removeModifier(FORM_HEALTH_UUID);
            if (d.created && d.race.bonusHealth > 0) {      // грифон: +5 сердец
                hp.addTransientModifier(new AttributeModifier(RACE_HEALTH_UUID, "ponyrpg_race_health", d.race.bonusHealth, AttributeModifier.Operation.ADDITION));
            }
            if (d.created && t.healthDelta() != 0) {
                hp.addTransientModifier(new AttributeModifier(FORM_HEALTH_UUID, "ponyrpg_form_health", t.healthDelta(), AttributeModifier.Operation.ADDITION));
            }
        }

        AttributeInstance sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp != null) {
            sp.removeModifier(FORM_SPEED_UUID);
            if (d.created && Math.abs(t.speedMult() - 1.0) > 0.01) {
                sp.addTransientModifier(new AttributeModifier(FORM_SPEED_UUID, "ponyrpg_form_speed", t.speedMult() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Вызывается каждый тик: бонус скорости только во время бега. */
    public static void updateSprintModifier(ServerPlayer p, PlayerRpgData d) {
        AttributeInstance sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp == null) return;
        double bonus = d.created ? Balance.sprintBonus(d.level(Stat.AGILITY)) : 0;
        boolean want = bonus > 0 && p.isSprinting();
        AttributeModifier cur = sp.getModifier(SPRINT_UUID);
        if (cur != null && (!want || Math.abs(cur.getAmount() - bonus) > 1e-6)) {
            sp.removeModifier(SPRINT_UUID);
            cur = null;
        }
        if (want && cur == null) {
            sp.addTransientModifier(new AttributeModifier(SPRINT_UUID, "ponyrpg_agility", bonus, AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    // ------------------------------------------------------------------ опыт
    public static void gainXp(ServerPlayer p, PlayerRpgData d, Stat stat, int amount) {
        if (!d.created || amount <= 0) return;
        int before = d.level(stat);
        int gained = d.addXp(stat, amount);
        if (gained <= 0) return;
        int now = d.level(stat);
        p.sendSystemMessage(Component.translatable("msg.ponyrpg.levelup", stat.displayName(), now)
                .withStyle(s -> s.withColor(stat.color).withBold(true)));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.2f);
        if (stat == Stat.STRENGTH) applyAttributes(p);
        if (stat == Stat.MAGIC) {
            d.ensureSpellSelection();
            for (Spell sp : Spell.values()) {
                if (sp.requiredMagic > before && sp.requiredMagic <= now) {
                    p.sendSystemMessage(Component.translatable("msg.ponyrpg.spell_learned", sp.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
        }
        if (stat == Stat.AGILITY && d.race.canFly()) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.flight_faster"), true);
        }
        d.dirty = true;
    }

    // ------------------------------------------------------------------ создание персонажа
    public static void createCharacter(ServerPlayer p, Packets.CreateCharacter m) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || d.created) return;
        Race race = Race.byIndex(m.race);
        d.createCharacter(race, m.gender, m.coat, m.mane, m.accent, m.eyes, m.maneStyle, m.tailStyle, m.eyeStyle, m.mark, m.accessory);
        applyAttributes(p);
        p.setHealth(p.getMaxHealth());
        p.refreshDimensions();
        sync(p);
        p.sendSystemMessage(Component.translatable("msg.ponyrpg.welcome", race.displayName()).withStyle(ChatFormatting.GOLD));
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
    }

    // ------------------------------------------------------------------ действия (кнопки)
    public static void handleAction(ServerPlayer p, int action) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        switch (action) {
            case Packets.Action.CAST -> {
                if (!d.isRaging(p.level().getGameTime())) {
                    if (d.race.canCast) SpellCaster.cast(p, d);
                    else if (d.race == Race.CHANGELING) MobAbilities.use(p, d);
                    else p.displayClientMessage(Component.translatable("msg.ponyrpg.no_magic"), true);
                }
            }
            case Packets.Action.CYCLE_SPELL -> {
                if (d.race.canCast) {
                    d.cycleSpell();
                    if (d.beamOn && d.selected() != com.ponyrpg.data.Spell.BEAM) SpellCaster.setBeam(p, d, false);
                }
            }
            case Packets.Action.KIRIN_RAGE -> KirinAbility.activate(p, d);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ полёт
    public static void setFlying(ServerPlayer p, boolean active) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.canFly()) return;
        if (d.flying != active) {
            d.flying = active;
            if (active) p.resetFallDistance();
            d.dirty = true;
        }
    }

    // ------------------------------------------------------------------ формы чейнджлинга
    public static void changeForm(ServerPlayer p, String form) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created || d.race != Race.CHANGELING) return;
        if (form.isEmpty()) {
            if (!d.form.isEmpty()) applyForm(p, d, "");
            return;
        }
        SeenPlayers sp = SeenPlayers.get(p.server);
        FormRegistry.Req req = FormRegistry.requirementFor(form, sp.players);
        if (req == null) return;
        if (!FormRegistry.unlocked(d, req)) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.form_locked", req.stat().displayName(), req.level()).withStyle(ChatFormatting.RED), true);
            return;
        }
        applyForm(p, d, form);
    }

    private static void applyForm(ServerPlayer p, PlayerRpgData d, String form) {
        FormEffects.clear(p, d);
        d.form = form;
        if (!"minecraft:witch".equals(form)) d.witchCharges = 0;
        d.mobCd = 0L;
        d.dirty = true;
        applyAttributes(p);
        p.refreshDimensions();
        ServerLevel level = (ServerLevel) p.level();
        level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 25, 0.4, 0.5, 0.4, 0.05);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0f, 1.0f);
        p.displayClientMessage(Component.translatable(form.isEmpty() ? "msg.ponyrpg.form_reverted" : "msg.ponyrpg.form_changed"), true);
    }

    // ------------------------------------------------------------------ диалоги
    public static void dialog(ServerPlayer p, int entityId, int option) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        Entity e = p.level().getEntity(entityId);
        if (!(e instanceof AbstractVillager v) || p.distanceToSqr(e) > 36.0) return;
        DialogOption[] opts = DialogOption.values();
        if (option < 0 || option >= opts.length) return;
        DialogOption o = opts[option];
        if (d.level(Stat.CHARISMA) < o.minCharisma) return;

        long now = p.level().getGameTime();
        String key = p.getUUID() + "|" + v.getUUID() + "|" + option;
        Long until = DIALOG_COOLDOWNS.get(key);
        if (until != null && now < until) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.dialog_cooldown"), true);
            return;
        }
        DIALOG_COOLDOWNS.put(key, now + o.cooldown);

        switch (o) {
            case GREET -> {
                if (v instanceof Villager vil) vil.getGossips().add(p.getUUID(), GossipType.MINOR_POSITIVE, 5);
            }
            case RUMORS -> {
                if (v instanceof Villager vil) vil.getGossips().add(p.getUUID(), GossipType.MINOR_POSITIVE, 10);
            }
            case DISCOUNT -> p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 12000, 0));
            case FAVOR -> {
                ItemStack gift = switch (p.getRandom().nextInt(4)) {
                    case 0 -> new ItemStack(Items.BREAD, 3);
                    case 1 -> new ItemStack(Items.APPLE, 2);
                    case 2 -> new ItemStack(Items.GOLDEN_CARROT, 1);
                    default -> new ItemStack(Items.EMERALD, 2);
                };
                ItemHandlerHelper.giveItemToPlayer(p, gift);
            }
            case SECRET -> {
                ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Items.DIAMOND, 1 + p.getRandom().nextInt(2)));
                ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Items.EMERALD, 4));
            }
        }
        int line = 1 + p.getRandom().nextInt(2);
        p.sendSystemMessage(Component.translatable("chat.type.text", v.getDisplayName(),
                Component.translatable("dialog.ponyrpg.reply." + o.id + "." + line)));
        p.level().playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
        gainXp(p, d, Stat.CHARISMA, o.xp);
        d.dirty = true;
    }

    // ------------------------------------------------------------------ ведьма: выбор зелья
    public static void setWitchPotion(ServerPlayer p, int index) {
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created || d.race != Race.CHANGELING || !"minecraft:witch".equals(d.form)) return;
        d.witchPotion = Math.floorMod(index, WitchPotions.COUNT);
        d.witchCharges = WitchPotions.CHARGES;
        d.dirty = true;
        p.displayClientMessage(Component.translatable("msg.ponyrpg.witch_ready", WitchPotions.name(d.witchPotion), WitchPotions.CHARGES), true);
    }
}
