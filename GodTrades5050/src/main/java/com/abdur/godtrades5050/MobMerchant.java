package com.abdur.godtrades5050;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

/**
 * Merchant adapter wrapping any living Mob so it can open a Villager-style
 * trade UI and persist its rolled MerchantOffers in NBT.
 */
public class MobMerchant implements Merchant {

    public static final String NBT_OFFERS_KEY = "GodTradesMobOffers";

    private final Mob mob;
    private @Nullable Player tradingPlayer;
    private MerchantOffers offers;

    public MobMerchant(Mob mob) {
        this.mob = mob;
        this.offers = loadOrCreateOffers(mob);
    }

    private static MerchantOffers loadOrCreateOffers(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        if (data.contains(NBT_OFFERS_KEY)) {
            MerchantOffers decoded = decodeOffers(mob.registryAccess(), data.get(NBT_OFFERS_KEY));
            if (decoded != null && !decoded.isEmpty()) {
                return decoded;
            }
        }
        MerchantOffers generated = MobTradeCatalog.generateOffers(mob, mob.registryAccess(), mob.getRandom());
        saveOffers(mob, generated);
        return generated;
    }

    @Nullable
    public static MerchantOffers decodeOffers(net.minecraft.core.HolderLookup.Provider registries, @Nullable Tag tag) {
        if (tag == null) {
            return null;
        }
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        return MerchantOffers.CODEC.parse(ops, tag).result().orElse(null);
    }

    @Nullable
    public static Tag encodeOffers(net.minecraft.core.HolderLookup.Provider registries, MerchantOffers offers) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        return MerchantOffers.CODEC.encodeStart(ops, offers).result().orElse(null);
    }

    public static void saveOffers(Mob mob, MerchantOffers offers) {
        Tag encoded = encodeOffers(mob.registryAccess(), offers);
        if (encoded != null) {
            mob.getPersistentData().put(NBT_OFFERS_KEY, encoded);
        }
    }

    public Mob getMob() {
        return mob;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        saveOffers(mob, offers);

        if (tradingPlayer != null && offer.shouldRewardExp() && offer.getXp() > 0) {
            tradingPlayer.giveExperiencePoints(offer.getXp());
        }

        if (mob.level() instanceof ServerLevel serverLevel) {
            ParticleOptions particle = mob instanceof Animal
                    ? ParticleTypes.HEART
                    : ParticleTypes.HAPPY_VILLAGER;
            serverLevel.sendParticles(
                    particle,
                    mob.getX(),
                    mob.getY() + mob.getBbHeight() * 0.75D,
                    mob.getZ(),
                    5,
                    0.3D,
                    0.2D,
                    0.3D,
                    0.02D
            );
            mob.playAmbientSound();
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
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return mob.level().isClientSide;
    }
}
