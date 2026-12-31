package com.abdur.necromancy.people;

import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.RealmSites;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Someone who lives in a realm's village: trades, keeps near home and knows the way to the castle. */
public class RealmVillager extends AbstractVillager implements GeoEntity {
    private static final Map<EntityType<?>, VillagerKind> KINDS = new HashMap<>();
    private static final int RESTOCK = 24000;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private long restockedAt;
    private int line;
    private long greetedAt = -1200;
    /** How many things each villager has to say. */
    public static final int LINES = 4;

    public RealmVillager(EntityType<? extends RealmVillager> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    /** What a kind does to greet someone, when it is not a wave. */
    public static final Map<String, String> GREETINGS = new HashMap<>();

    public static void define(EntityType<?> type, VillagerKind kind) {
        KINDS.put(type, kind);
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractVillager.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30)
                .add(Attributes.MOVEMENT_SPEED, .45)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    /** Makes this place home. */
    public void live(BlockPos square) {
        restrictTo(square, 22);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, RealmCreature.class, 10, .6, .75,
                other -> other instanceof RealmCreature c && c.kind().temper() == CreatureKind.Temper.HOSTILE));
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, .6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .55));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading() || isBaby())
            return super.mobInteract(player, hand);
        if (level() instanceof ServerLevel server) {
            Act act = Act.in(server.dimension());
            if (act != null && RealmSites.arena(server, act) != null)
                player.displayClientMessage(Component.translatable("compass.necromancy.arena",
                        RealmSites.way(player, RealmSites.arena(server, act))), true);
            say(player);
            triggerAnim("action", "wave");
            if (player.isShiftKeyDown())
                return InteractionResult.CONSUME;
            if (server.getGameTime() - restockedAt > RESTOCK) {
                restockedAt = server.getGameTime();
                getOffers().forEach(MerchantOffer::resetUses);
            }
            if (!getOffers().isEmpty()) {
                setTradingPlayer(player);
                openTradingScreen(player, getDisplayName(), 1);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** The next piece of advice. */
    private void say(Player player) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
        player.sendSystemMessage(Component.translatable("dialogue.necromancy." + id + "." + line, player.getDisplayName()));
        line = (line + 1) % LINES;
    }

    /** Waves to someone who comes by, and gets on with work when alone. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive() || isTrading() || tickCount % 40 != 0)
            return;
        if (level().getNearestPlayer(this, 7) != null) {
            if (level().getGameTime() - greetedAt > 1200) {
                greetedAt = level().getGameTime();
                triggerAnim("action", "wave");
                playSound(SoundEvents.VILLAGER_YES, 1, getVoicePitch());
            }
        } else if (random.nextInt(6) == 0 && getNavigation().isDone())
            triggerAnim("action", "work");
    }

    @Override
    protected void updateTrades() {
        VillagerKind kind = KINDS.get(getType());
        for (VillagerKind.Trade trade : kind.trades().get())
            getOffers().add(trade.offer());
        if (kind.map() != null && level() instanceof ServerLevel server)
            VillagerMaps.offer(server, kind.map()).ifPresent(getOffers()::add);
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
    }

    @Override
    @Nullable
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("Home", getRestrictCenter().asLong());
        tag.putLong("Restocked", restockedAt);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home"))
            live(BlockPos.of(tag.getLong("Home")));
        restockedAt = tag.getLong("Restocked");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + "walk");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(state.isMoving() ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 3, state -> PlayState.STOP)
                .triggerableAnim("wave", RawAnimation.begin().thenPlay(id + GREETINGS.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath(), "wave")))
                .triggerableAnim("work", RawAnimation.begin().thenPlay(id + "work")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
