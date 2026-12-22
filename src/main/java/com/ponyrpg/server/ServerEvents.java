package com.ponyrpg.server;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.client.ClientHooks;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.FormRegistry;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.RpgCapability;
import com.ponyrpg.data.SeenPlayers;
import com.ponyrpg.data.Stat;
import com.ponyrpg.data.Spell;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.AnimalTameEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID)
public final class ServerEvents {
    private ServerEvents() {}

    /** Нейтральные мобы, которых харизма умиротворяет. */
    private static final Set<EntityType<?>> NEUTRAL = Set.of(
            EntityType.PIGLIN, EntityType.IRON_GOLEM, EntityType.BEE, EntityType.ENDERMAN, EntityType.LLAMA,
            EntityType.TRADER_LLAMA, EntityType.WOLF, EntityType.POLAR_BEAR, EntityType.PANDA, EntityType.DOLPHIN,
            EntityType.GOAT, EntityType.ZOMBIFIED_PIGLIN);

    // =================================================================== вход/выход/респавн
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SeenPlayers seen = SeenPlayers.get(p.server);
        boolean changed = seen.add(p.getUUID(), p.getGameProfile().getName());
        ServerLogic.sendSeenPlayers(p);
        if (changed) {
            for (ServerPlayer other : p.server.getPlayerList().getPlayers()) {
                if (other != p) ServerLogic.sendSeenPlayers(other);
            }
        }
        PlayerRpgData d = RpgCapability.get(p);
        if (d != null) {
            d.hasLast = false;
            d.flying = false;
            d.beamOn = false;
            d.shotCharges = Balance.SHOT_MAX_CHARGES;
            d.shotRechargeEnd = 0L;
            d.ensureSpellSelection();
        }
        ServerLogic.applyAttributes(p);
        p.refreshDimensions();
        ServerLogic.sync(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d != null) {
            d.hasLast = false;
            d.beamOn = false;
            d.shotCharges = Balance.SHOT_MAX_CHARGES;
            d.shotRechargeEnd = 0L;
        }
        ServerLogic.applyAttributes(p);
        p.refreshDimensions();
        ServerLogic.sync(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d != null) {
            d.hasLast = false;
            d.beamOn = false;
            d.shotCharges = Balance.SHOT_MAX_CHARGES;
            d.shotRechargeEnd = 0L;
        }
        p.refreshDimensions();
        ServerLogic.sync(p);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer receiver) {
            ServerLogic.syncTo(target, receiver);
        }
    }

    // =================================================================== тик игрока
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side != LogicalSide.SERVER) return;
        if (!(e.player instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null) return;

        if (!d.created) {
            if (d.dirty) {
                d.dirty = false;
                ServerLogic.sync(p);
            }
            return;
        }

        long now = p.level().getGameTime();

        // --- ловкость: опыт за бег и полёт
        double dx = p.getX() - d.lastX, dy = p.getY() - d.lastY, dz = p.getZ() - d.lastZ;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (d.hasLast && horiz < 5.0 && !p.isPassenger()) {
            if (d.flying) {
                d.flyDist += horiz + Math.abs(dy) * 0.5;
                if (d.flyDist >= 20) {
                    d.flyDist -= 20;
                    ServerLogic.gainXp(p, d, Stat.AGILITY, 1);
                }
            } else if (p.isSprinting() && p.onGround()) {
                d.sprintDist += horiz;
                if (d.sprintDist >= 6) {
                    d.sprintDist -= 6;
                    ServerLogic.gainXp(p, d, Stat.AGILITY, 1);
                }
            }
        }
        d.lastX = p.getX();
        d.lastY = p.getY();
        d.lastZ = p.getZ();
        d.hasLast = true;

        ServerLogic.updateSprintModifier(p, d);

        // --- право на полёт (чтобы сервер не кикал за «Flying is not enabled»)
        boolean canFly = d.canFly();
        if (!p.isCreative() && !p.isSpectator()) {
            if (canFly && !p.getAbilities().mayfly) {
                p.getAbilities().mayfly = true;
                d.grantedFly = true;
                p.onUpdateAbilities();
            } else if (!canFly && d.grantedFly) {
                p.getAbilities().mayfly = false;
                p.getAbilities().flying = false;
                d.grantedFly = false;
                p.onUpdateAbilities();
            }
        }
        // ванильный (творческий) полёт для летающих рас в выживании запрещён: остаётся только динамический
        if (canFly && !p.isCreative() && !p.isSpectator() && p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        if (d.flying) {
            if (!canFly || p.isInWater() || p.isInLava() || p.isPassenger()) {
                d.flying = false;
                d.dirty = true;
            } else {
                p.resetFallDistance();
            }
        }

        // --- смена расы/форма
        if (d.race != Race.CHANGELING && !d.form.isEmpty()) {
            d.form = "";
            d.dirty = true;
            p.refreshDimensions();
        }

        // --- конец ярости кирина
        if (d.rageEnd != 0L && d.rageEnd <= now) {
            d.rageEnd = 0L;
            d.dirty = true;
        }

        if (d.beamOn) {
            if (!d.race.canCast || !p.isAlive() || p.isSpectator() || d.isRaging(now) || d.selected() != Spell.BEAM)
                SpellCaster.setBeam(p, d, false);
            else SpellCaster.tickBeam(p, d, now);
        }

        // --- восстановление зарядов магического выстрела
        if (d.shotCharges < Balance.SHOT_MAX_CHARGES && d.shotRechargeEnd > 0L && now >= d.shotRechargeEnd) {
            d.shotCharges++;
            d.shotRechargeEnd = d.shotCharges < Balance.SHOT_MAX_CHARGES ? now + Balance.SHOT_RECHARGE_TICKS : 0L;
            d.dirty = true;
        }

        // --- плюсы и минусы облика чейнджлинга
        FormEffects.tick(p, d, now);

        if (d.dirty) {
            d.dirty = false;
            ServerLogic.sync(p);
        }
    }

    // =================================================================== опыт: сила
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        // атакующий
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && e.getEntity() != attacker) {
            PlayerRpgData d = RpgCapability.get(attacker);
            if (d != null && d.created) {
                if (e.getSource().getDirectEntity() == attacker) {
                    ServerLogic.gainXp(attacker, d, Stat.STRENGTH, Math.max(1, (int) Math.ceil(e.getAmount() / 3.0f)));
                }
                KirinAbility.addGauge(attacker, d, e.getAmount() * 1.5f);
            }
        }
        // получатель урона (кирин копит ярость)
        if (e.getEntity() instanceof ServerPlayer victim) {
            PlayerRpgData d = RpgCapability.get(victim);
            if (d != null && d.created) {
                KirinAbility.addGauge(victim, d, e.getAmount() * 2.0f);
            }
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        PlayerRpgData d = RpgCapability.get(e.getEntity());
        if (d == null || !d.created) return;
        e.setNewSpeed((float) (e.getNewSpeed() * Balance.mineSpeedMult(d.level(Stat.STRENGTH))));
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        float hardness = e.getState().getDestroySpeed(e.getLevel(), e.getPos());
        if (hardness < 0.5f) return;
        ServerLogic.gainXp(p, d, Stat.STRENGTH, Math.max(1, Math.round(hardness)));
    }

    // =================================================================== опыт: ловкость
    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        if (++d.jumpCount >= 8) {
            d.jumpCount = 0;
            ServerLogic.gainXp(p, d, Stat.AGILITY, 1);
        }
    }

    // =================================================================== опыт: магия
    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack item = e.getItem();
        if (!(item.getItem() instanceof PotionItem)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d != null && d.created) ServerLogic.gainXp(p, d, Stat.MAGIC, 3);
    }

    // =================================================================== опыт: харизма
    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d != null && d.created) ServerLogic.gainXp(p, d, Stat.CHARISMA, 4);
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() instanceof ServerPlayer p) {
            PlayerRpgData d = RpgCapability.get(p);
            if (d != null && d.created) ServerLogic.gainXp(p, d, Stat.CHARISMA, 3);
        }
    }

    @SubscribeEvent
    public static void onTame(AnimalTameEvent e) {
        if (e.getTamer() instanceof ServerPlayer p) {
            PlayerRpgData d = RpgCapability.get(p);
            if (d != null && d.created) ServerLogic.gainXp(p, d, Stat.CHARISMA, 10);
        }
    }

    // =================================================================== харизма: цены
    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu menu)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        double discount = Balance.tradeDiscount(d.level(Stat.CHARISMA));
        if (discount <= 0) return;
        for (MerchantOffer offer : menu.getOffers()) {
            int base = offer.getBaseCostA().getCount();
            int cut = (int) Math.floor(base * discount);
            if (cut > 0) offer.addToSpecialPriceDiff(-cut);
        }
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu menu)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        for (MerchantOffer offer : menu.getOffers()) offer.resetSpecialPriceDiff();
    }

    // =================================================================== харизма: диалоги (Shift + ПКМ по жителю)
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof AbstractVillager villager)) return;
        Player p = e.getEntity();
        if (!p.isShiftKeyDown() || e.getHand() != InteractionHand.MAIN_HAND) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) {
            int id = villager.getId();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openDialog(id));
        }
    }

    // =================================================================== агро мобов
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent e) {
        LivingEntity mobEntity = e.getEntity();
        if (!(e.getNewTarget() instanceof ServerPlayer p) || !(mobEntity instanceof Mob mob)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;

        // чейнджлинг в облике моба: сородичи не нападают
        if (d.race == Race.CHANGELING && !d.form.isEmpty()) {
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            if (key != null && d.form.equals(key.toString())) {
                e.setCanceled(true);
                return;
            }
        }
        // харизма успокаивает нейтральных мобов (если игрок сам их не бил)
        if (d.level(Stat.CHARISMA) >= 10 && NEUTRAL.contains(mob.getType()) && mob.getLastHurtByMob() != p) {
            e.setCanceled(true);
            return;
        }
        // кирин: враждебные мобы замечают на несколько блоков позже
        if (d.race == Race.KIRIN && mob instanceof Enemy) {
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            if (mob.distanceTo(p) > Math.max(2.0, range - 5.0)) {
                e.setCanceled(true);
            }
        }
    }

    // =================================================================== кирин: 2 секунды бессмертия
    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || d.immortalEnd <= p.level().getGameTime()) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;   // пустота, /kill
        e.setCanceled(true);
    }

    // =================================================================== размер хитбокса (пони ниже человека)
    @SubscribeEvent
    public static void onSize(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PlayerRpgData d = RpgCapability.get(p);
        if (d == null || !d.created) return;
        Pose pose = e.getPose();
        if (pose != Pose.STANDING && pose != Pose.CROUCHING) return;
        boolean crouch = pose == Pose.CROUCHING;

        EntityType<?> disguise = d.race == Race.CHANGELING ? FormRegistry.typeOf(d.form) : null;
        float w, h, eye;
        if (disguise != null) {
            EntityDimensions dim = disguise.getDimensions();
            w = Math.max(0.3f, Math.min(1.2f, dim.width));
            h = Math.max(0.4f, Math.min(2.6f, dim.height));
            eye = h * 0.85f;
        } else {
            float sc = d.race.scale;                 // грифон крупнее
            w = 0.7f * sc;
            h = (crouch ? 1.25f : 1.45f) * sc;
            eye = (crouch ? 1.05f : 1.25f) * sc;
        }
        e.setNewSize(EntityDimensions.scalable(w, h), false);
        e.setNewEyeHeight(eye);
    }
}
