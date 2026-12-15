package com.abdur.godtrades5050;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Ricardo Milos: peaceful 100-heart (200 HP) Wandering Trader variant that follows nearby
 * players, plays looping DotA music audible within 25 blocks until death/despawn, sells the
 * DotA Music Disc, Red Head Bandana, and USA Flag Shorts, and despawns 10 minutes after spawning.
 */
public class RicardoEntity extends PathfinderMob implements Merchant {

    public static final int POST_TRADE_DESPAWN_TICKS = 10 * 60 * 20; // 10 minutes = 12,000 ticks
    public static final double RICARDO_MAX_HEALTH = 200.0D; // 100 hearts

    private static final String NBT_OFFERS = "RicardoOffers";
    private static final String NBT_DESPAWN_TIMER = "RicardoDespawnTimer";

    private @Nullable Player tradingPlayer;
    private @Nullable MerchantOffers offers;
    private int postTradeDespawnTicks = POST_TRADE_DESPAWN_TICKS;

    public RicardoEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, RICARDO_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FollowNearbyPlayerGoal(this, 1.0D, 3.5F, 36.0F));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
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
    public boolean canDrownInFluidType(FluidType type) {
        return false;
    }

    @Override
    protected int decreaseAirSupply(int currentAir) {
        return currentAir;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_DROWNING)) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) {
            if (this.tradingPlayer != null && this.tradingPlayer != player) {
                player.displayClientMessage(
                        Component.literal("Ricardo is already trading with someone!").withStyle(ChatFormatting.YELLOW),
                        true
                );
                return InteractionResult.CONSUME;
            }
            this.getNavigation().stop();
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isAlive()) {
            return;
        }

        // Periodic music notes floating out of the companion Jukebox beside Ricardo
        if (this.tickCount % 12 == 0 && this.level() instanceof ServerLevel serverLevel) {
            double rad = Math.toRadians(this.yBodyRot);
            double jx = this.getX() + Math.cos(rad) * 0.95D;
            double jz = this.getZ() + Math.sin(rad) * 0.95D;
            serverLevel.sendParticles(
                    ParticleTypes.NOTE,
                    jx, this.getY() + 0.92D, jz,
                    1, 0.12D, 0.08D, 0.12D, 0.02D
            );
        }

        if (this.postTradeDespawnTicks > 0) {
            this.postTradeDespawnTicks--;
            if (this.postTradeDespawnTicks == 0) {
                if (this.tradingPlayer != null) {
                    this.tradingPlayer.closeContainer();
                }
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ParticleTypes.POOF,
                            this.getX(), this.getY() + 1.0D, this.getZ(),
                            20, 0.4D, 0.5D, 0.4D, 0.04D
                    );
                    serverLevel.sendParticles(
                            ParticleTypes.NOTE,
                            this.getX(), this.getY() + 1.4D, this.getZ(),
                            10, 0.5D, 0.4D, 0.5D, 0.02D
                    );
                }
                this.discard();
            }
        }
    }

    public int getPostTradeDespawnTicks() {
        return postTradeDespawnTicks;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean causedByPlayer) {
        super.dropCustomDeathLoot(level, damageSource, causedByPlayer);
        this.spawnAtLocation(Items.JUKEBOX);
    }

    public static MerchantOffers buildDefaultOffers(Level level) {
        return buildDefaultOffers(level.registryAccess(), level.random);
    }

    public static MerchantOffers buildDefaultOffers(HolderLookup.Provider registries, RandomSource random) {
        MerchantOffers list = new MerchantOffers();
        list.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(RicardoRegistry.RED_BANDANA.get(), 1),
                16, 15, 0.05F
        ));
        list.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(RicardoRegistry.USA_SHORTS.get(), 1),
                16, 15, 0.05F
        ));
        list.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(RicardoRegistry.DOTA_MUSIC_DISC.get(), 1),
                8, 25, 0.05F
        ));
        // Fixed 2 Emerald price for a Jukebox
        list.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.JUKEBOX, 1),
                16, 10, 0.0F
        ));
        // Fixed 1 Emerald price for 5 End Rods
        list.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 1),
                new ItemStack(Items.END_ROD, 5),
                16, 10, 0.0F
        ));
        // Classic 50/50 GodTrades bonus slot
        ItemStack bonus = random.nextBoolean()
                ? VillagerTradeHandler.FiftyFiftyGodListing.createGodItem(
                        registries, VillagerProfession.ARMORER, random)
                : new ItemStack(Items.GOLDEN_APPLE, 4);
        list.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), bonus, 16, 30, 0.05F));
        return list;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = buildDefaultOffers(this.level());
        }
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (this.tradingPlayer != null && offer.shouldRewardExp() && offer.getXp() > 0) {
            this.tradingPlayer.giveExperiencePoints(offer.getXp());
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.NOTE,
                    this.getX(), this.getY() + 1.8D, this.getZ(),
                    6, 0.35D, 0.25D, 0.35D, 0.02D
            );
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_CELEBRATE;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_DESPAWN_TIMER, this.postTradeDespawnTicks);
        if (this.offers != null) {
            var encoded = MobMerchant.encodeOffers(this.registryAccess(), this.offers);
            if (encoded != null) {
                tag.put(NBT_OFFERS, encoded);
            }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(NBT_DESPAWN_TIMER)) {
            int loadedTimer = tag.getInt(NBT_DESPAWN_TIMER);
            this.postTradeDespawnTicks = loadedTimer > 0 ? loadedTimer : POST_TRADE_DESPAWN_TICKS;
        }
        if (tag.contains(NBT_OFFERS)) {
            MerchantOffers loaded = MobMerchant.decodeOffers(this.registryAccess(), tag.get(NBT_OFFERS));
            if (loaded != null && !loaded.isEmpty()) {
                if (loaded.stream().noneMatch(o -> o.getResult().is(Items.JUKEBOX))) {
                    loaded.add(new MerchantOffer(
                            new ItemCost(Items.EMERALD, 2),
                            new ItemStack(Items.JUKEBOX, 1),
                            16, 10, 0.0F
                    ));
                }
                if (loaded.stream().noneMatch(o -> o.getResult().is(Items.END_ROD))) {
                    loaded.add(new MerchantOffer(
                            new ItemCost(Items.EMERALD, 1),
                            new ItemStack(Items.END_ROD, 5),
                            16, 10, 0.0F
                    ));
                }
                this.offers = loaded;
            }
        }
    }

    private static final class FollowNearbyPlayerGoal extends Goal {
        private final RicardoEntity ricardo;
        private final double speedModifier;
        private final float stopDistanceSq;
        private final float searchRadius;
        private @Nullable Player target;
        private int recalcTicks;

        FollowNearbyPlayerGoal(RicardoEntity ricardo, double speedModifier, float stopDistance, float searchRadius) {
            this.ricardo = ricardo;
            this.speedModifier = speedModifier;
            this.stopDistanceSq = stopDistance * stopDistance;
            this.searchRadius = searchRadius;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.ricardo.getTradingPlayer() != null) {
                return false;
            }
            Player nearest = this.ricardo.level().getNearestPlayer(this.ricardo, this.searchRadius);
            if (nearest == null || nearest.isSpectator()) {
                return false;
            }
            this.target = nearest;
            return this.ricardo.distanceToSqr(nearest) > this.stopDistanceSq;
        }

        @Override
        public boolean canContinueToUse() {
            return this.ricardo.getTradingPlayer() == null
                    && this.target != null
                    && this.target.isAlive()
                    && !this.target.isSpectator()
                    && this.ricardo.distanceToSqr(this.target) > this.stopDistanceSq
                    && this.ricardo.distanceToSqr(this.target) < this.searchRadius * this.searchRadius;
        }

        @Override
        public void start() {
            this.recalcTicks = 0;
        }

        @Override
        public void stop() {
            this.target = null;
            this.ricardo.setSprinting(false);
            this.ricardo.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.target == null) {
                return;
            }
            this.ricardo.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
            double distSq = this.ricardo.distanceToSqr(this.target);
            boolean shouldSprint = distSq > 100.0D; // Run when more than 10 blocks away
            this.ricardo.setSprinting(shouldSprint);
            if (--this.recalcTicks <= 0) {
                this.recalcTicks = 10;
                double speed = shouldSprint ? this.speedModifier * 1.48D : this.speedModifier;
                this.ricardo.getNavigation().moveTo(this.target, speed);
            }
        }
    }
}
