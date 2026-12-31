package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.people.RealmVillager;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.jetbrains.annotations.Nullable;

/**
 * A void villager with a bed, a place of work and a day: out to work in the morning, to the square in the afternoon,
 * home at evening, asleep at night, and indoors whenever something hostile comes near. The void has no moving sun, so
 * the day is told by the world's clock.
 */
public class Folk extends RealmVillager {
    @Nullable
    private BlockPos bed, work, square;
    private int danger;
    private int nextBedSearch;

    public Folk(EntityType<? extends RealmVillager> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder folkAttributes() {
        return RealmVillager.attributes().add(Attributes.FOLLOW_RANGE, 96).add(Attributes.STEP_HEIGHT, 1);
    }

    public void settle(BlockPos bed, BlockPos work, BlockPos square) {
        this.bed = bed;
        this.work = work;
        live(square);
    }

    @Override
    public void live(BlockPos square) {
        this.square = square;
        restrictTo(square, 90);
    }

    @Nullable
    public BlockPos bed() {
        return bed;
    }

    /** Where this villager belongs at a time of day. */
    @Nullable
    public BlockPos goalAt(long time, boolean threatened) {
        long day = time % 24000;
        if (threatened || day >= 12000)
            return bed;
        return day < 9000 ? work : square;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new Routine());
    }

    /** Never steps off a ledge into the void. */
    @Override
    public int getMaxFallDistance() {
        return 1;
    }

    @Override
    protected boolean isImmobile() {
        return isSleeping() || super.isImmobile();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive() || (tickCount + getId()) % 20 != 0)
            return;
        if (!level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(14, 6, 14), VVEntities::hostile).isEmpty())
            danger = 10;
        else if (danger > 0)
            danger--;
        long day = level().getGameTime() % 24000;
        if (isSleeping()) {
            if (day < 12000 || danger > 0)
                stopSleeping();
        } else if (bed != null && day >= 13000 && danger == 0 && !isTrading() && bed.distToCenterSqr(position()) < 6) {
            if (level().getBlockState(bed).is(BlockTags.BEDS)) {
                getNavigation().stop();
                startSleeping(bed);
            }
        }
        if (bed != null && tickCount >= nextBedSearch && level().isLoaded(bed) && !level().getBlockState(bed).is(BlockTags.BEDS)) {
            nextBedSearch = tickCount + 600;
            findBed();
        }
    }

    /** A home that has been broken is swapped for a free bed near the square. */
    private void findBed() {
        BlockPos centre = square != null ? square : blockPosition();
        Set<BlockPos> occupied = new HashSet<>();
        for (Folk neighbour : level().getEntitiesOfClass(Folk.class, getBoundingBox().inflate(48), other -> other != this))
            if (neighbour.bed != null)
                occupied.add(neighbour.bed);
        for (BlockPos pos : BlockPos.withinManhattan(centre, 18, 4, 18)) {
            if (!level().isLoaded(pos))
                continue;
            var state = level().getBlockState(pos);
            if (state.is(BlockTags.BEDS) && state.getValue(BedBlock.PART) == BedPart.HEAD
                    && !occupied.contains(pos)) {
                bed = pos.immutable();
                return;
            }
        }
        nextBedSearch = tickCount + 1200;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isSleeping() && !level().isClientSide)
            stopSleeping();
        return super.mobInteract(player, hand);
    }

    @Override
    protected void updateTrades() {
        super.updateTrades();
        if (getType() != VVEntities.LIBRARIAN.get())
            return;
        var enchantments = level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var picks = new net.minecraft.resources.ResourceKey[] {Enchantments.FEATHER_FALLING, Enchantments.PROTECTION, Enchantments.EFFICIENCY,
                Enchantments.UNBREAKING, Enchantments.RESPIRATION};
        for (int i = 0; i < 2; i++) {
            @SuppressWarnings("unchecked")
            net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key = picks[random.nextInt(picks.length)];
            getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, 12 + i * 4), java.util.Optional.of(new ItemCost(Items.BOOK)),
                    EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantments.getHolderOrThrow(key), 1 + i)), 2, 5, .05f));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (bed != null)
            tag.putLong("Bed", bed.asLong());
        if (work != null)
            tag.putLong("Work", work.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Bed"))
            bed = BlockPos.of(tag.getLong("Bed"));
        if (tag.contains("Work"))
            work = BlockPos.of(tag.getLong("Work"));
    }

    private final class Routine extends Goal {
        private int wait;

        private Routine() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Nullable
        private BlockPos target() {
            return goalAt(level().getGameTime(), danger > 0);
        }

        @Override
        public boolean canUse() {
            BlockPos to = target();
            // At work and in the square they potter about; only too far off is a reason to walk back
            double near = danger > 0 || level().getGameTime() % 24000 >= 12000 ? 2 : 36;
            return !isTrading() && to != null && to.distToCenterSqr(position()) > near;
        }

        @Override
        public void start() {
            wait = 0;
        }

        @Override
        public void tick() {
            BlockPos to = target();
            if (to != null && wait-- <= 0) {
                wait = 20;
                getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, danger > 0 ? .75 : .55);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
