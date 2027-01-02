package com.abdur.lastremains.entity;

import com.abdur.lastremains.animation.CorpseAnimation;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.grave.GraveSystem;
import com.abdur.lastremains.inventory.CorpseContainerAccess;
import com.abdur.lastremains.inventory.CorpseInventory;
import com.abdur.lastremains.inventory.CorpseMenu;
import com.abdur.lastremains.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Persistent grounded player corpse entity storing the dead player's profile, pose,
 * decay stage, and 41-slot recoverable inventory. Fire, lava, void, and damage immune.
 */
public final class PlayerCorpseEntity extends Entity implements CorpseContainerAccess, MenuProvider {
    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> OWNER_NAME =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<CompoundTag> PROFILE_TAG =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> POSE_ID =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DEATH_GAME_TIME =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DECAY_STAGE =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANIM_TICKS =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> EQUIPMENT_TAG =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> SLIM_MODEL =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DEATH_YAW =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HAS_ITEMS =
            SynchedEntityData.defineId(PlayerCorpseEntity.class, EntityDataSerializers.BOOLEAN);

    private CorpseData data = CorpseData.createDefault();
    private final CorpseInventory inventory = new CorpseInventory();
    private int emptyTicks = 0;

    // Client-side caches to eliminate per-frame NBT deserialization and 10-tick animation stutter
    private ResolvableProfile cachedClientProfile;
    private ItemStack[] cachedClientEquipment;
    private int clientAnimTicks = -1;

    public PlayerCorpseEntity(EntityType<? extends PlayerCorpseEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public static PlayerCorpseEntity create(ServerLevel level, CorpseData data, CorpseInventory capturedInventory) {
        PlayerCorpseEntity entity = ModRegistries.PLAYER_CORPSE.get().create(level);
        if (entity == null) {
            throw new IllegalStateException("Failed to create PlayerCorpseEntity");
        }
        entity.data = CorpseData.copyOf(data);
        capturedInventory.moveAllTo(entity.inventory);
        entity.setYRot(data.getDeathYaw());
        entity.syncAllFromData();
        entity.syncEquipmentSnapshot();
        return entity;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER_UUID, Optional.empty());
        builder.define(OWNER_NAME, "Unknown");
        builder.define(PROFILE_TAG, new CompoundTag());
        builder.define(POSE_ID, CorpsePose.BACK_DEATH.getId());
        builder.define(DEATH_GAME_TIME, 0L);
        builder.define(DECAY_STAGE, CorpseData.STAGE_FRESH);
        builder.define(ANIM_TICKS, 0);
        builder.define(EQUIPMENT_TAG, new CompoundTag());
        builder.define(SLIM_MODEL, false);
        builder.define(DEATH_YAW, 0.0F);
        builder.define(HAS_ITEMS, true);
    }

    private void syncAllFromData() {
        entityData.set(OWNER_UUID, Optional.of(data.getOwnerUuid()));
        entityData.set(OWNER_NAME, data.getOwnerName());
        entityData.set(PROFILE_TAG, CorpseData.encodeProfile(data.getProfile()));
        entityData.set(POSE_ID, data.getPose().getId());
        entityData.set(DEATH_GAME_TIME, data.getDeathGameTime());
        entityData.set(DECAY_STAGE, data.computeDecayStage(level().getGameTime()));
        entityData.set(SLIM_MODEL, data.isSlimModel());
        entityData.set(DEATH_YAW, data.getDeathYaw());
        entityData.set(HAS_ITEMS, !inventory.isCompletelyEmpty());
    }

    public void syncEquipmentSnapshot() {
        if (!level().isClientSide) {
            entityData.set(EQUIPMENT_TAG, inventory.saveEquipmentSnapshot(level().registryAccess()));
            entityData.set(HAS_ITEMS, !inventory.isCompletelyEmpty());
        }
    }

    @Override
    public void tick() {
        super.tick();

        // Never visually or physically burn
        if (getRemainingFireTicks() > 0) {
            super.setRemainingFireTicks(0);
        }

        // Fluid-aware safe settling: float gently on water, hover safely above lava, settle softly on ground
        if (!isNoGravity()) {
            Vec3 motion = getDeltaMovement();
            BlockPos pos = blockPosition();
            FluidState hereFluid = level().getFluidState(pos);
            FluidState aboveFluid = level().getFluidState(pos.above());
            FluidState belowFluid = level().getFluidState(pos.below());

            if (CorpseConfig.isFloatOnFluidsEnabled() && !hereFluid.isEmpty()) {
                double dy;
                if (!aboveFluid.isEmpty()) {
                    // Submerged inside water or lava — gently rise to surface
                    dy = 0.14D;
                } else {
                    double surfaceY = pos.getY() + hereFluid.getHeight(level(), pos);
                    double targetY = surfaceY + (hereFluid.is(FluidTags.LAVA) ? 0.22D : -0.05D);
                    dy = Mth.clamp((targetY - getY()) * 0.30D, -0.08D, 0.16D);
                }
                setDeltaMovement(motion.x * 0.2D, dy, motion.z * 0.2D);
                move(MoverType.SELF, getDeltaMovement());
            } else if (CorpseConfig.isFloatOnFluidsEnabled() && !belowFluid.isEmpty() && belowFluid.is(FluidTags.LAVA)) {
                double targetY = (pos.getY() - 1) + belowFluid.getHeight(level(), pos.below()) + 0.22D;
                if (getY() <= targetY + 0.15D) {
                    double dy = Math.abs(targetY - getY()) > 0.01D
                            ? Mth.clamp((targetY - getY()) * 0.30D, -0.08D, 0.16D)
                            : 0.0D;
                    setDeltaMovement(motion.x * 0.2D, dy, motion.z * 0.2D);
                    if (getDeltaMovement().lengthSqr() > 1.0E-6D) {
                        move(MoverType.SELF, getDeltaMovement());
                    }
                } else {
                    double dy = Math.max(-0.6D, motion.y - 0.06D);
                    setDeltaMovement(motion.x * 0.6D, dy, motion.z * 0.6D);
                    move(MoverType.SELF, getDeltaMovement());
                }
            } else {
                double dy = onGround() ? Math.max(0.0D, motion.y) : Math.max(-0.6D, motion.y - 0.06D);
                setDeltaMovement(motion.x * 0.6D, dy, motion.z * 0.6D);
                if (getDeltaMovement().lengthSqr() > 1.0E-6D || !onGround()) {
                    move(MoverType.SELF, getDeltaMovement());
                }
            }
        }

        if (level().isClientSide) {
            if (clientAnimTicks < 0) {
                long deathTime = entityData.get(DEATH_GAME_TIME);
                long elapsed = deathTime > 0L ? Math.max(0L, level().getGameTime() - deathTime) : 0L;
                clientAnimTicks = (int) Math.min(CorpseAnimation.SETTLE_DURATION_TICKS, elapsed);
            } else if (clientAnimTicks < CorpseAnimation.SETTLE_DURATION_TICKS) {
                clientAnimTicks++;
            }
            tickClientParticles();
            return;
        }

        // Advance settling animation ticks up to SETTLE_DURATION_TICKS
        int anim = entityData.get(ANIM_TICKS);
        if (anim < CorpseAnimation.SETTLE_DURATION_TICKS) {
            entityData.set(ANIM_TICKS, anim + 1);
        }

        // Safety net if entity somehow falls below build min
        if (getY() < level().getMinBuildHeight() + 1) {
            setPos(getX(), level().getMinBuildHeight() + 2.0D, getZ());
            setDeltaMovement(Vec3.ZERO);
        }

        // Low-overhead server checks once per second
        if (tickCount % 20 != 0) {
            return;
        }

        long now = level().getGameTime();
        int newStage = data.computeDecayStage(now);
        if (newStage != entityData.get(DECAY_STAGE)) {
            entityData.set(DECAY_STAGE, newStage);
        }

        if (CorpseConfig.isGraveConversionEnabled() && data.isExpired(now)) {
            GraveSystem.convertCorpseToGrave(this);
            return;
        }

        int emptyDespawnSeconds = CorpseConfig.getAutoDespawnEmptySeconds();
        if (emptyDespawnSeconds > 0 && inventory.isCompletelyEmpty()) {
            emptyTicks += 20;
            if (emptyTicks >= emptyDespawnSeconds * 20) {
                discard();
            }
        } else {
            emptyTicks = 0;
        }
    }

    private void tickClientParticles() {
        int anim = getAnimTicks();
        if (CorpseConfig.isDeathAnimationEnabled() && CorpseAnimation.shouldEmitImpactDust(anim)) {
            for (int i = 0; i < 2; i++) {
                double ox = (random.nextDouble() - 0.5D) * 0.9D;
                double oz = (random.nextDouble() - 0.5D) * 0.9D;
                level().addParticle(ParticleTypes.POOF, getX() + ox, getY() + 0.08D, getZ() + oz, 0.0D, 0.02D, 0.0D);
            }
        }

        if (CorpseConfig.isSoulParticlesEnabled()) {
            int interval = CorpseConfig.getSoulParticleIntervalTicks();
            if (tickCount % interval == 0) {
                double ox = (random.nextDouble() - 0.5D) * 0.90D;
                double oz = (random.nextDouble() - 0.5D) * 0.90D;
                double oy = 0.95D + random.nextDouble() * 0.60D;
                boolean vibrant = hasClientItems() && getDecayStage() < CorpseData.STAGE_DECAYED;
                level().addParticle(
                        vibrant ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL,
                        getX() + ox, getY() + oy, getZ() + oz, 0.0D, 0.025D, 0.0D
                );
            }
        }

        if (CorpseConfig.isSoulAmbientSoundEnabled()
                && tickCount > 40
                && tickCount % 180 == 0
                && random.nextInt(2) == 0
                && level().getNearestPlayer(this, 10.0D) != null) {
            level().playLocalSound(
                    getX(), getY() + 1.2D, getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT,
                    0.12F,
                    1.35F + random.nextFloat() * 0.25F,
                    false
            );
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        long now = level().getGameTime();
        if (!data.canAccess(serverPlayer, now)) {
            sendProtectionMessage(serverPlayer, data, now);
            return InteractionResult.FAIL;
        }

        ItemStack held = serverPlayer.getItemInHand(hand);
        if (CorpseConfig.isBurialEnabled() && held.getItem() instanceof ShovelItem) {
            if (tryBury(serverPlayer)) {
                return InteractionResult.CONSUME;
            }
        }

        serverPlayer.openMenu(this, buf -> CorpseMenu.writeOpenData(buf, this, now));
        return InteractionResult.CONSUME;
    }

    public static void sendProtectionMessage(ServerPlayer player, CorpseData data, long now) {
        long rem = data.remainingProtectionSeconds(now);
        Component msg;
        if (rem < 0L) {
            msg = Component.translatable("message.lastremains.protected_owner", data.getOwnerName())
                    .withStyle(ChatFormatting.RED);
        } else {
            msg = Component.translatable("message.lastremains.protected_timer", data.getOwnerName(), formatDuration(rem))
                    .withStyle(ChatFormatting.GOLD);
        }
        player.displayClientMessage(msg, true);
    }

    public static String formatDuration(long seconds) {
        long m = seconds / 60L;
        long s = seconds % 60L;
        return m > 0 ? String.format("%dm %02ds", m, s) : String.format("%ds", s);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public void lavaHurt() {
        // Never burns or takes damage in lava
    }

    @Override
    public void setRemainingFireTicks(int remainingFireTicks) {
        super.setRemainingFireTicks(0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // Expand upward & slightly outward so the floating soul spirit, ribbons, rune circle & mist never frustum-cull
        return getBoundingBox().inflate(1.2D, 0.0D, 1.2D).expandTowards(0.0D, 4.8D, 0.0D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.data = CorpseData.load(tag, level().registryAccess());
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            this.inventory.load(tag.getCompound("Inventory"), level().registryAccess());
        }
        entityData.set(ANIM_TICKS, tag.getInt("AnimTicks"));
        this.emptyTicks = tag.getInt("EmptyTicks");
        syncAllFromData();
        syncEquipmentSnapshot();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        data.save(tag, level().registryAccess());
        tag.put("Inventory", inventory.save(new CompoundTag(), level().registryAccess()));
        tag.putInt("AnimTicks", entityData.get(ANIM_TICKS));
        tag.putInt("EmptyTicks", emptyTicks);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0D;
    }

    @Override
    public CorpseInventory getCorpseInventory() {
        return inventory;
    }

    @Override
    public CorpseData getCorpseData() {
        return data;
    }

    @Override
    public int getDecayStage() {
        return entityData.get(DECAY_STAGE);
    }

    @Override
    public boolean isGrave() {
        return false;
    }

    @Override
    public boolean isStillValidFor(Player player) {
        return !isRemoved()
                && player.distanceToSqr(this) <= 64.0D
                && data.canAccess(player, level().getGameTime());
    }

    @Override
    public boolean tryBury(ServerPlayer actor) {
        if (isRemoved() || !(level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        BlockPos placed = GraveSystem.convertCorpseToGrave(this);
        if (placed != null) {
            serverLevel.playSound(null, placed, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.9F, 0.85F);
            actor.displayClientMessage(
                    Component.translatable("message.lastremains.buried", data.getOwnerName()).withStyle(ChatFormatting.GRAY),
                    true
            );
            return true;
        }
        return false;
    }

    @Override
    public void markContainerDirty() {
        syncEquipmentSnapshot();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("entity.lastremains.player_corpse.named", getClientOwnerName());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CorpseMenu(containerId, playerInventory, this);
    }

    // ---- Client-safe synced getters (cached, invalidated on sync updates) ----

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PROFILE_TAG.equals(key) || OWNER_UUID.equals(key) || OWNER_NAME.equals(key)) {
            cachedClientProfile = null;
        } else if (EQUIPMENT_TAG.equals(key)) {
            cachedClientEquipment = null;
        } else if (ANIM_TICKS.equals(key) && level().isClientSide && clientAnimTicks < 0) {
            clientAnimTicks = entityData.get(ANIM_TICKS);
        }
    }

    public UUID getClientOwnerUuid() {
        return entityData.get(OWNER_UUID).orElse(data.getOwnerUuid());
    }

    public String getClientOwnerName() {
        return entityData.get(OWNER_NAME);
    }

    public ResolvableProfile getClientProfile() {
        if (cachedClientProfile == null) {
            CompoundTag tag = entityData.get(PROFILE_TAG);
            UUID uuid = getClientOwnerUuid();
            String name = getClientOwnerName();
            cachedClientProfile = (tag == null || tag.isEmpty())
                    ? new ResolvableProfile(new GameProfile(uuid, name))
                    : CorpseData.decodeProfile(tag, uuid, name);
        }
        return cachedClientProfile;
    }

    public CorpsePose getClientPose() {
        return CorpsePose.byId(entityData.get(POSE_ID));
    }

    public int getAnimTicks() {
        if (level().isClientSide && clientAnimTicks >= 0) {
            return clientAnimTicks;
        }
        return entityData.get(ANIM_TICKS);
    }

    public boolean isClientSlimModel() {
        return entityData.get(SLIM_MODEL);
    }

    public float getClientDeathYaw() {
        return entityData.get(DEATH_YAW);
    }

    public boolean hasClientItems() {
        return entityData.get(HAS_ITEMS);
    }

    public long getClientDeathGameTime() {
        return entityData.get(DEATH_GAME_TIME);
    }

    public ItemStack[] getClientEquipment() {
        if (cachedClientEquipment == null) {
            cachedClientEquipment = CorpseInventory.loadEquipmentSnapshot(
                    entityData.get(EQUIPMENT_TAG), level().registryAccess());
        }
        return cachedClientEquipment;
    }
}
