package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModSets;
import com.abdur.necromancy.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A copy of light of the Royal Throwing Star. The real star stays in the hand, so it can't be lost. */
public class ThrownStar extends ThrowableItemProjectile {
    public static final float DAMAGE = 8;
    private static final int LIFETIME = 60;

    public ThrownStar(EntityType<? extends ThrownStar> type, Level level) {
        super(type, level);
    }

    public ThrownStar(Level level, LivingEntity thrower, ItemStack star) {
        super(ModEntities.THROWN_STAR.get(), thrower, level);
        setItem(star);
    }

    @Override
    protected Item getDefaultItem() {
        return ModSets.STAR.get();
    }

    /** Lets a hit count as a hit with the star, so it can trigger abilities and collect souls. */
    @Override
    public ItemStack getWeaponItem() {
        return getItem();
    }

    @Override
    protected double getDefaultGravity() {
        return .012;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (tickCount > LIFETIME)
                discard();
            else if (tickCount > 1)
                level.sendParticles(Theme.ROYAL.spark(), getX(), getY() + .1, getZ(), 1, .05, .05, .05, 0);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(Theme.ROYAL.spark(), getX(), getY(), getZ(), 12, .15, .15, .15, .08);
            ModSounds.play(this, ModSounds.HIT, .5f);
            discard();
        }
    }
}
