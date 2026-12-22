package com.ponyrpg.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/** Магический выстрел единорога: летит по взгляду без гравитации, в цвете магии стрелка. Без частиц. */
public class MagicShot extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(MagicShot.class, EntityDataSerializers.INT);
    private static final int LIFETIME = 40;   // тиков полёта

    private float damage = 6f;

    public MagicShot(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    public MagicShot(Level level, LivingEntity owner, float damage) {
        super(PonyEntities.MAGIC_SHOT.get(), owner, level);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(COLOR, 0xFFFFFF);
    }

    public void setMagicColor(int color) { entityData.set(COLOR, color); }

    public int magicColor() { return entityData.get(COLOR); }

    @Override
    protected float getGravity() { return 0f; }   // прямой выстрел, без падения

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > LIFETIME) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        Entity owner = getOwner();
        Entity target = hit.getEntity();
        if (target != owner && target instanceof LivingEntity) {
            DamageSource src = damageSources().indirectMagic(this, owner != null ? owner : this);
            target.hurt(src, damage);
        }
        impact();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (!level().isClientSide) impact();
    }

    /** Попадание: только звук, никаких частиц. */
    private void impact() {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.6f, 1.5f);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putFloat("damage", damage);
        t.putInt("color", magicColor());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("damage")) damage = t.getFloat("damage");
        if (t.contains("color")) setMagicColor(t.getInt("color"));
    }
}
