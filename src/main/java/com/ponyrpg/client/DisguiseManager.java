package com.ponyrpg.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ponyrpg.data.FormRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Облики чейнджлинга. Для каждого замаскированного игрока держим «куклу» —
 * клиентскую сущность, не добавленную в мир; её рисует обычный диспетчер рендера.
 */
public final class DisguiseManager {
    private DisguiseManager() {}

    private static final class Entry {
        String form;
        Entity entity;
        boolean broken;
    }

    private static final Map<UUID, Entry> ENTRIES = new HashMap<>();
    private static final Set<Entity> DUMMIES = Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean isDummy(Entity e) {
        return DUMMIES.contains(e);
    }

    public static void clear() {
        ENTRIES.clear();
        DUMMIES.clear();
    }

    /** Кукла для игрока (создаётся при необходимости); null, если форма недоступна. */
    public static Entity get(Player player, String form) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return null;
        Entry en = ENTRIES.get(player.getUUID());
        if (en != null && en.form.equals(form)) return en.broken ? null : en.entity;
        if (en != null) DUMMIES.remove(en.entity);

        en = new Entry();
        en.form = form;
        try {
            if (form.startsWith(FormRegistry.PLAYER_PREFIX)) {
                String[] parts = form.split(":", 3);
                en.entity = new RemotePlayer(level, new GameProfile(UUID.fromString(parts[1]), parts[2]));
            } else {
                EntityType<?> type = FormRegistry.typeOf(form);
                en.entity = type == null ? null : type.create(level);
            }
        } catch (Throwable t) {
            en.entity = null;
        }
        if (en.entity == null) en.broken = true;
        else DUMMIES.add(en.entity);
        ENTRIES.put(player.getUUID(), en);
        return en.broken ? null : en.entity;
    }

    /** Раз в клиентский тик: переносим позу игрока на куклу и тикаем её (для анимации ходьбы). */
    public static void tick(Minecraft mc) {
        if (mc.level == null) return;
        Iterator<Map.Entry<UUID, Entry>> it = ENTRIES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Entry> me = it.next();
            Entry en = me.getValue();
            Player p = mc.level.getPlayerByUUID(me.getKey());
            if (p == null || en.broken || en.entity == null) {
                if (p == null) {
                    DUMMIES.remove(en.entity);
                    it.remove();
                }
                continue;
            }
            Entity d = en.entity;
            try {
                d.setOldPosAndRot();
                d.setPos(p.getX(), p.getY(), p.getZ());
                d.setYRot(p.getYRot());
                d.setXRot(p.getXRot());
                d.yRotO = p.yRotO;
                d.xRotO = p.xRotO;
                d.tickCount = p.tickCount;
                if (d instanceof LivingEntity le) {
                    le.yBodyRot = p.yBodyRot;
                    le.yBodyRotO = p.yBodyRotO;
                    le.yHeadRot = p.yHeadRot;
                    le.yHeadRotO = p.yHeadRotO;
                    le.hurtTime = p.hurtTime;
                    le.hurtDuration = p.hurtDuration;
                    le.swinging = p.swinging;
                    le.swingTime = p.swingTime;
                    le.swingingArm = p.swingingArm;
                    le.attackAnim = p.attackAnim;
                    le.oAttackAnim = p.oAttackAnim;
                    le.setOnGround(p.onGround());
                    le.setShiftKeyDown(p.isShiftKeyDown());
                    le.setSprinting(p.isSprinting());
                }
                d.tick();
            } catch (Throwable t) {
                en.broken = true;
                DUMMIES.remove(d);
            }
        }
    }

    public static void render(Player player, Entity dummy, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float yaw = Mth.rotLerp(pt, player.yRotO, player.getYRot());
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().render(dummy, 0.0, 0.0, 0.0, yaw, pt, ps, buf, light);
        } catch (Throwable t) {
            Entry en = ENTRIES.get(player.getUUID());
            if (en != null) en.broken = true;
        }
    }
}
