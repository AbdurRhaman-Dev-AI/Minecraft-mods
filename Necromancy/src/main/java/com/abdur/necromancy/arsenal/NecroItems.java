package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModSounds;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** The vanilla item types with an animated model on top. */
public final class NecroItems {
    private NecroItems() {}

    public static class Sword extends SwordItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Sword(String model, @Nullable Ability favourite, Tier tier, Properties properties) {
            super(tier, properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            if (!entity.level().isClientSide)
                ModSounds.play(entity, model.endsWith("hammer") || model.endsWith("mace") ? ModSounds.SWING_HEAVY : theme() == Theme.INFERNO ? ModSounds.SWING_FIRE : ModSounds.SWING_LIGHT, .6f);
            return false;
        }
    }

    public static class Pickaxe extends PickaxeItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Pickaxe(String model, @Nullable Ability favourite, Tier tier, Properties properties) {
            super(tier, properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            return false;
        }
    }

    public static class Axe extends AxeItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Axe(String model, @Nullable Ability favourite, Tier tier, Properties properties) {
            super(tier, properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            if (!entity.level().isClientSide && theme() != Theme.NECRO)
                ModSounds.play(entity, ModSounds.SWING_HEAVY, .5f);
            return false;
        }
    }

    public static class Shovel extends ShovelItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Shovel(String model, @Nullable Ability favourite, Tier tier, Properties properties) {
            super(tier, properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            return false;
        }
    }

    public static class Hoe extends HoeItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Hoe(String model, @Nullable Ability favourite, Tier tier, Properties properties) {
            super(tier, properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            return false;
        }
    }

    public static class Rod extends FishingRodItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;

        public Rod(String model, Properties properties) {
            super(properties);
            this.model = model;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide) {
                play(player, player.getItemInHand(hand), "cast");
                ModSounds.play(player, ModSounds.ROD_CAST, .4f);
            }
            return super.use(level, player, hand);
        }
    }

    public static class Bow extends BowItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Bow(String model, @Nullable Ability favourite, Properties properties) {
            super(properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
            if (player.isUsingItem() && !level.isClientSide) {
                play(player, player.getItemInHand(hand), "draw");
                ModSounds.play(player, ModSounds.BOW_DRAW, .5f);
            }
            return result;
        }

        @Override
        public void onStopUsing(ItemStack stack, LivingEntity entity, int count) {
            play(entity, stack, "release");
        }

        /** One arrow in four becomes a soul arrow that follows its target. */
        @Override
        public AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectile, ItemStack weapon) {
            if (arrow.getOwner() != null && !arrow.level().isClientSide)
                ModSounds.play(arrow.getOwner(), ModSounds.BOW_SHOOT, .7f);
            return SoulArrows.maybeTrack(super.customArrow(arrow, projectile, weapon), theme());
        }
    }

    public static class Crossbow extends CrossbowItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;
        @Nullable
        private final Ability favourite;

        public Crossbow(String model, @Nullable Ability favourite, Properties properties) {
            super(properties);
            this.model = model;
            this.favourite = favourite;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Nullable
        @Override
        public Ability favourite() {
            return favourite != null ? favourite : theme() == Theme.NECRO ? null : theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
            if (player.isUsingItem() && !level.isClientSide) {
                play(player, player.getItemInHand(hand), "load");
                ModSounds.play(player, ModSounds.CROSSBOW_LOAD, .5f);
            }
            return result;
        }

        @Override
        public void onStopUsing(ItemStack stack, LivingEntity entity, int count) {
            stop(entity, stack, "load");
        }

        @Override
        public void performShooting(Level level, LivingEntity shooter, InteractionHand hand, ItemStack weapon, float velocity, float inaccuracy, @Nullable LivingEntity target) {
            super.performShooting(level, shooter, hand, weapon, velocity, inaccuracy, target);
            play(shooter, weapon, "fire");
            if (!level.isClientSide)
                ModSounds.play(shooter, ModSounds.CROSSBOW_SHOOT, .8f);
        }

        /** One arrow in four becomes a soul arrow that follows its target. */
        @Override
        public AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectile, ItemStack weapon) {
            return SoulArrows.maybeTrack(super.customArrow(arrow, projectile, weapon), theme());
        }
    }

    public static class Shield extends ShieldItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;

        public Shield(String model, Properties properties) {
            super(properties);
            this.model = model;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
            if (player.isUsingItem())
                play(player, player.getItemInHand(hand), "block");
            return result;
        }
    }

    public static class Trophy extends Item implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;

        public Trophy(String model, Properties properties) {
            super(properties);
            this.model = model;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
            play(entity, stack, "attack");
            return false;
        }
    }

    /** Right click throws a copy of light. The star itself stays in the hand and loses one use. */
    public static class Star extends Item implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;

        public Star(String model, Properties properties) {
            super(properties);
            this.model = model;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public boolean rollsAbilities() {
            return true;
        }

        @Override
        public Ability favourite() {
            return theme().signature();
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide) {
                ThrownStar star = new ThrownStar(level, player, stack);
                star.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.9f, .3f);
                level.addFreshEntity(star);
                play(player, stack, "attack");
                ModSounds.play(player, ModSounds.STAR_THROW, .6f);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }
            player.getCooldowns().addCooldown(this, 14);
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
            return repair.is(com.abdur.necromancy.registry.ModItems.BLACK_BONE.get());
        }

        @Override
        public int getEnchantmentValue() {
            return 18;
        }
    }

    /** Works in every bow and always follows its target. */
    public static class HolyArrow extends ArrowItem implements NecroAnimated {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String model;

        public HolyArrow(String model, Properties properties) {
            super(properties);
            this.model = model;
            GeoItem.registerSyncedAnimatable(this);
        }

        @Override
        public String modelName() {
            return model;
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
            AbstractArrow arrow = super.createArrow(level, ammo, shooter, weapon);
            arrow.setBaseDamage(arrow.getBaseDamage() + .5);
            if (!level.isClientSide)
                SoulArrows.track(arrow, theme());
            return arrow;
        }
    }
}
