package com.abdur.necromancy.frost;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModFrost;
import com.abdur.necromancy.registry.ModPrep;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The player's companion. She is an ordinary tamed Frost Cacel, so staying, following, defending and her shield, dash,
 * beam and storm all come from the taming code; this only adds how she is rescued, travels and is called back.
 */
final class Luma {
    /** On her while she is penned in by the pack, and once she belongs to somebody. */
    static final String CORNERED = "necromancy_luma_cornered", FREED = "necromancy_luma_freed", COMPANION = "necromancy_luma";
    private static final String GEN = "necromancy_luma_gen_";
    private static final int RECALL_PRICE = 3;

    /** Players who have just changed realm, and the realm they left. */
    private static final List<Travel> TRAVELLING = new ArrayList<>();

    private record Travel(UUID player, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> from) {
    }

    private Luma() {
    }

    @Nullable
    static RealmCreature spawn(ServerLevel level, BlockPos at) {
        RealmCreature luma = ModFrost.FROST_CACEL.get().create(level);
        if (luma == null)
            return null;
        luma.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        luma.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        luma.setForm(0);
        luma.setPersistenceRequired();
        luma.setCustomName(Component.translatable("entity.necromancy.frost_cacel.luma"));
        luma.setCustomNameVisible(true);
        level.addFreshEntity(luma);
        return luma;
    }

    /** Touching her while she is still a stranger. */
    static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof RealmCreature luma))
            return;
        // Tags are not sent to the client; a cacel that stands without a mind of its own is the cornered one there
        boolean cornered = event.getLevel().isClientSide ? luma.isNoAi() && luma.kind().id().equals("frost_cacel")
                : luma.getTags().contains(CORNERED);
        if (!cornered)
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(luma.level() instanceof ServerLevel level))
            return;
        FrostData data = FrostData.of(level.getServer());
        if (!luma.getTags().contains(FREED)) {
            player.displayClientMessage(Component.translatable("frost.necromancy.luma.cornered"), true);
            return;
        }
        if (data.friends.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.translatable("frost.necromancy.luma.already"), true);
            return;
        }
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean tonic = heals(held);
        if (!tonic && !held.is(ModPrep.FROST_CRYSTAL.get())) {
            player.displayClientMessage(Component.translatable("frost.necromancy.luma.hurt"), true);
            return;
        }
        held.consume(1, player);
        if (tonic && !player.hasInfiniteMaterials() && !player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE)))
            player.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        luma.removeTag(CORNERED);
        luma.removeTag(FREED);
        luma.addTag(COMPANION);
        luma.addTag(GEN + 0);
        luma.setNoAi(false);
        luma.setInvulnerable(false);
        data.friends.put(player.getUUID(), new FrostData.Friend(luma.getUUID(), 0));
        data.setDirty();
        luma.tame(player);
        level.sendParticles(ParticleTypes.HEART, luma.getX(), luma.getY(1), luma.getZ(), 12, .6, .4, .6, .02);
        level.sendParticles(ParticleTypes.END_ROD, luma.getX(), luma.getY(.5), luma.getZ(), 60, 1.5, 1, 1.5, .05);
        level.playSound(null, luma.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 2, 1.2f);
        player.sendSystemMessage(Component.translatable("frost.necromancy.luma.joined"));
        BlockPos grove = data.place("grove");
        if (grove != null)
            player.sendSystemMessage(Component.translatable("frost.necromancy.to_shrine",
                    RealmSites.way(player, grove.east(FrostPlaces.SHRINE))));
    }

    /** A potion or food that mends. */
    private static boolean heals(ItemStack stack) {
        if (stack.is(Items.GOLDEN_APPLE))
            return true;
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null)
            for (MobEffectInstance effect : potion.getAllEffects())
                if (effect.getEffect().equals(MobEffects.HEAL) || effect.getEffect().equals(MobEffects.REGENERATION))
                    return true;
        return false;
    }

    static void fell(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RealmCreature luma) || !luma.getTags().contains(COMPANION) || luma.owner() == null
                || !(luma.level() instanceof ServerLevel level))
            return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(luma.owner());
        if (owner != null)
            owner.sendSystemMessage(Component.translatable("frost.necromancy.luma.fell", RECALL_PRICE));
    }

    /** A body from before she was last called back does not return to the world. */
    static void joining(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof RealmCreature luma)
                || !luma.getTags().contains(COMPANION) || luma.owner() == null)
            return;
        FrostData.Friend friend = FrostData.of(level.getServer()).friends.get(luma.owner());
        if (friend != null && !luma.getTags().contains(GEN + friend.gen))
            event.setCanceled(true);
    }

    static void changedRealm(PlayerEvent.PlayerChangedDimensionEvent event) {
        TRAVELLING.add(new Travel(event.getEntity().getUUID(), event.getFrom()));
    }

    /** Brings her through after her owner, unless she was told to stay. */
    static void travel(MinecraftServer server) {
        if (TRAVELLING.isEmpty())
            return;
        for (Travel travel : List.copyOf(TRAVELLING)) {
            ServerPlayer player = server.getPlayerList().getPlayer(travel.player());
            ServerLevel from = server.getLevel(travel.from());
            if (player == null || from == null || from == player.level())
                continue;
            FrostData.Friend friend = FrostData.of(server).friends.get(travel.player());
            if (friend != null && from.getEntity(friend.luma) instanceof RealmCreature luma && luma.isAlive() && !luma.sitting())
                luma.changeDimension(new DimensionTransition(player.serverLevel(), player.position(), Vec3.ZERO,
                        player.getYRot(), 0, DimensionTransition.DO_NOTHING));
        }
        TRAVELLING.clear();
    }

    static void clear() {
        TRAVELLING.clear();
    }

    /** At the shrine: brings her to her owner. Free while she can be found here, otherwise for frost crystals. */
    static void recall(ServerLevel level, BlockPos shrine, ServerPlayer player) {
        FrostData data = FrostData.of(level.getServer());
        FrostData.Friend friend = data.friends.get(player.getUUID());
        if (friend == null)
            return;
        Entity here = level.getEntity(friend.luma);
        if (here != null && here.isAlive()) {
            if (here.distanceToSqr(player) > 144)
                here.teleportTo(player.getX(), player.getY(), player.getZ());
            return;
        }
        int has = player.getInventory().countItem(ModPrep.FROST_CRYSTAL.get());
        if (has < RECALL_PRICE && !player.hasInfiniteMaterials()) {
            player.sendSystemMessage(Component.translatable("frost.necromancy.luma.price", RECALL_PRICE));
            return;
        }
        // A body in another realm, if it is still about, goes first
        for (ServerLevel other : level.getServer().getAllLevels()) {
            Entity old = other.getEntity(friend.luma);
            if (old != null)
                old.discard();
        }
        friend.gen++;
        RealmCreature luma = spawn(level, player.blockPosition());
        if (luma == null)
            return;
        if (!player.hasInfiniteMaterials())
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(ModPrep.FROST_CRYSTAL.get()), RECALL_PRICE,
                    player.inventoryMenu.getCraftSlots());
        luma.addTag(COMPANION);
        luma.addTag(GEN + friend.gen);
        luma.tame(player);
        friend.luma = luma.getUUID();
        data.setDirty();
        level.sendParticles(ParticleTypes.END_ROD, shrine.getX() + .5, shrine.getY() + 1, shrine.getZ() + .5, 60, 1, 1, 1, .08);
        player.sendSystemMessage(Component.translatable("frost.necromancy.luma.returned"));
    }
}
