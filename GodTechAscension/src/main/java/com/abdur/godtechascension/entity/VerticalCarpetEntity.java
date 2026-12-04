package com.abdur.godtechascension.entity;

import com.abdur.godtechascension.registry.ModEntities;
import com.abdur.godtechascension.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Zero-block-space glued wall carpet entity.
 * Sticks flush onto any vertical block surface (including Sable / Create Aeronautics physics objects)
 * without occupying the block space in front of it, allowing any other block to coexist in the
 * same block coordinate. Removed via Shift + Right-Click with a Create Wrench.
 */
public class VerticalCarpetEntity extends HangingEntity {

    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(VerticalCarpetEntity.class, EntityDataSerializers.INT);

    private static final TagKey<Item> TAG_WRENCHES =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    private static final ResourceLocation CREATE_WRENCH_ID =
            ResourceLocation.fromNamespaceAndPath("create", "wrench");
    private static final ResourceLocation CREATE_WRENCH_REMOVE_SOUND =
            ResourceLocation.fromNamespaceAndPath("create", "wrench_remove");

    private int supportCheckTicks;

    public VerticalCarpetEntity(EntityType<? extends VerticalCarpetEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = false;
        this.setDirection(Direction.NORTH);
    }

    public VerticalCarpetEntity(Level level, BlockPos pos, Direction facing, DyeColor color) {
        super(ModEntities.VERTICAL_CARPET.get(), level, pos);
        this.blocksBuilding = false;
        setColor(color);
        setDirection(facing.getAxis().isHorizontal() ? facing : Direction.NORTH);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLOR, DyeColor.WHITE.getId());
    }

    public DyeColor getColor() {
        return DyeColor.byId(this.entityData.get(DATA_COLOR));
    }

    public void setColor(DyeColor color) {
        this.entityData.set(DATA_COLOR, (color != null ? color : DyeColor.WHITE).getId());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_COLOR.equals(key)) {
            this.recalculateBoundingBox();
        }
    }

    @Override
    protected void setDirection(Direction facing) {
        Direction safe = facing != null && facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        super.setDirection(safe);
    }

    @Override
    protected AABB calculateBoundingBox(BlockPos pos, Direction direction) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        double t = 1.0D / 16.0D;
        return switch (direction) {
            case NORTH -> new AABB(x, y, z + 1.0D - t, x + 1.0D, y + 1.0D, z + 1.0D);
            case SOUTH -> new AABB(x, y, z, x + 1.0D, y + 1.0D, z + t);
            case WEST -> new AABB(x + 1.0D - t, y, z, x + 1.0D, y + 1.0D, z + 1.0D);
            case EAST -> new AABB(x, y, z, x + t, y + 1.0D, z + 1.0D);
            default -> new AABB(x, y, z + 1.0D - t, x + 1.0D, y + 1.0D, z + 1.0D);
        };
    }

    /**
     * Checks ONLY that the supporting wall block behind the carpet still exists and no duplicate
     * carpet occupies the exact same wall face — intentionally ignores blocks placed inside pos
     * so carpets can coexist with any block placed in the same space.
     */
    @Override
    public boolean survives() {
        BlockPos supportPos = this.pos.relative(this.direction.getOpposite());
        if (!this.level().isLoaded(supportPos)) {
            return true;
        }
        if (this.level().getBlockState(supportPos).isAir()) {
            return false;
        }
        return this.level().getEntities(
                this,
                this.getBoundingBox().deflate(0.01D),
                other -> other instanceof VerticalCarpetEntity vc && vc.getDirection() == this.direction
        ).isEmpty();
    }

    public static boolean isCreateWrench(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (CREATE_WRENCH_ID.equals(id)
                || ("create".equals(id.getNamespace()) && id.getPath().contains("wrench"))) {
            return true;
        }
        return stack.is(TAG_WRENCHES);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && isCreateWrench(held)) {
            if (!this.level().isClientSide) {
                removeWithWrench(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    /**
     * Un-glues the carpet when Shift + Right-Clicked with a Create Wrench, returning the item
     * to Survival players directly (matching Create IWrenchable behavior).
     */
    public void removeWithWrench(@Nullable Player player) {
        if (this.isRemoved()) {
            return;
        }
        this.playSound(SoundEvents.WOOL_BREAK, 1.0F, 1.0F);
        SoundEvent wrenchSound = BuiltInRegistries.SOUND_EVENT.get(CREATE_WRENCH_REMOVE_SOUND);
        if (wrenchSound != null) {
            this.playSound(wrenchSound, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        this.discard();
        if (player == null) {
            dropItem(null);
            return;
        }
        if (!player.isCreative()) {
            ItemStack refund = new ItemStack(ModItems.VERTICAL_CARPETS.get(getColor()).get());
            player.getInventory().placeItemBackInInventory(refund);
        }
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof Player player && !this.level().isClientSide) {
            player.displayClientMessage(
                    Component.translatable("message.godtechascension.vertical_carpet_glued")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(0.1D);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide) {
            this.checkBelowWorld();
            this.supportCheckTicks++;
            if (this.supportCheckTicks >= 20) {
                this.supportCheckTicks = 0;
                if (!this.survives()) {
                    this.discard();
                    this.dropItem(null);
                }
            }
        }
    }

    @Override
    public void move(MoverType type, Vec3 pos) {
        // Stay anchored even if blocks or entities move adjacent inside the same cell
    }

    @Override
    public void push(double x, double y, double z) {
        // Players/mobs brushing past the wall never pop the carpet off
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double maxDist = 64.0D * getViewScale();
        return distance < maxDist * maxDist;
    }

    @Override
    public void playPlacementSound() {
        this.playSound(SoundEvents.WOOL_PLACE, 1.0F, 1.0F);
    }

    @Override
    public void dropItem(@Nullable Entity breaker) {
        if (!this.level().isClientSide) {
            this.playSound(SoundEvents.WOOL_BREAK, 1.0F, 1.0F);
            if (breaker instanceof Player p && p.isCreative()) {
                return;
            }
            if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                this.spawnAtLocation(new ItemStack(ModItems.VERTICAL_CARPETS.get(getColor()).get()), 0.0F);
            }
        }
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.VERTICAL_CARPETS.get(getColor()).get());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Color", getColor().getId());
        tag.putInt("Facing", this.direction.get3DDataValue());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Color")) {
            setColor(DyeColor.byId(tag.getInt("Color")));
        }
        if (tag.contains("Facing")) {
            setDirection(Direction.from3DDataValue(tag.getInt("Facing")));
        } else {
            setDirection(Direction.NORTH);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, this.direction.get3DDataValue(), this.getPos());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDirection(Direction.from3DDataValue(packet.getData()));
    }
}
