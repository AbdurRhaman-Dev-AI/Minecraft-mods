package com.abdur.necromancy.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/** A hitbox over a visible part of a large boss. Melee and arrows work on it; the damage goes to the boss. */
public class BossPart extends PartEntity<BossEntity> {
    /**
     * @param left       blocks to the boss's left of its feet
     * @param up         height of the middle of the box
     * @param forward    blocks in front
     * @param multiplier damage taken through this part compared to the body
     */
    public record Spec(String name, double left, double up, double forward, float width, float height, float multiplier) {
    }

    public final Spec spec;

    public BossPart(BossEntity parent, Spec spec) {
        super(parent);
        this.spec = spec;
        refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return spec == null ? super.getDimensions(pose) : EntityDimensions.scalable(spec.width(), spec.height());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && getParent().hurtPart(this, source, amount);
    }

    @Override
    public boolean isPickable() {
        return getParent().isAlive();
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
