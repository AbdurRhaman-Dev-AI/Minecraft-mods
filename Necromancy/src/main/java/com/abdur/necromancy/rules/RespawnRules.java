package com.abdur.necromancy.rules;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModVoid;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;

/**
 * Death keeps a player in the dimension they died in: at their bed there, or else on safe ground near where they came in
 * or fell. A respawn anchor that works still takes them wherever it stands.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class RespawnRules {
    private static final String DATA = "necromancy_rules";
    private static final String BEDS = "beds";
    private static final String ENTRIES = "entries";

    private RespawnRules() {
    }

    /** The last bed used in each dimension is remembered, so a bed elsewhere does not make it forgotten. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void spawnSet(PlayerSetSpawnEvent event) {
        BlockPos pos = event.getNewSpawn();
        if (pos == null || !(event.getEntity() instanceof ServerPlayer player))
            return;
        ServerLevel level = player.server.getLevel(event.getSpawnLevel());
        if (level == null || !level.isLoaded(pos) || !(level.getBlockState(pos).getBlock() instanceof BedBlock))
            return;
        CompoundTag bed = new CompoundTag();
        bed.putLong("pos", pos.asLong());
        bed.putFloat("angle", player.getYRot());
        remember(player, BEDS, level, bed);
    }

    @SubscribeEvent
    static void arrived(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player))
            return;
        CompoundTag entry = new CompoundTag();
        entry.putLong("pos", player.blockPosition().asLong());
        remember(player, ENTRIES, player.serverLevel(), entry);
    }

    @SubscribeEvent
    static void respawn(PlayerRespawnPositionEvent event) {
        // Coming home through the End's exit is not a death
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player))
            return;
        ServerLevel died = player.serverLevel();
        DimensionTransition planned = event.getOriginalDimensionTransition();
        BlockPos spawn = player.getRespawnPosition();
        ServerLevel spawnLevel = player.server.getLevel(player.getRespawnDimension());
        BlockState at = spawn == null || spawnLevel == null ? null : spawnLevel.getBlockState(spawn);
        boolean found = at != null && !planned.missingRespawnBlock();
        if (found && (at.getBlock() instanceof RespawnAnchorBlock || spawnLevel == died && planned.newLevel() == died))
            return;
        // A bed that is still standing stays the spawn point, even where the game would call it unusable
        if (at != null && at.getBlock() instanceof BedBlock)
            event.setCopyOriginalSpawnPosition(true);

        Optional<DimensionTransition> bed = atBed(player, died);
        if (bed.isPresent()) {
            event.setDimensionTransition(bed.get());
        } else if (died.dimension() == Level.OVERWORLD) {
            // The world spawn is already in the right dimension
            if (planned.newLevel() != died || planned.missingRespawnBlock() && at != null && at.getBlock() instanceof BedBlock)
                event.setDimensionTransition(new DimensionTransition(died, player, DimensionTransition.DO_NOTHING));
        } else {
            CompoundTag entry = recall(player, ENTRIES, died);
            BlockPos fell = player.blockPosition();
            BlockPos spot = SafeSpot.find(died, entry == null ? fell : BlockPos.of(entry.getLong("pos")), fell, floor(died));
            event.setDimensionTransition(new DimensionTransition(died, Vec3.atBottomCenterOf(spot), Vec3.ZERO,
                    player.getYRot(), 0, DimensionTransition.DO_NOTHING));
        }
    }

    /** Below this a player of the void realm counts as falling and is thrown back. */
    private static int floor(ServerLevel level) {
        return level.dimension() == ModVoid.VOID_REALM ? Math.max(1, level.getMinBuildHeight() + 1) : level.getMinBuildHeight() + 1;
    }

    private static Optional<DimensionTransition> atBed(ServerPlayer player, ServerLevel level) {
        CompoundTag bed = recall(player, BEDS, level);
        BlockPos pos = null;
        float angle = 0;
        if (bed != null) {
            pos = BlockPos.of(bed.getLong("pos"));
            angle = bed.getFloat("angle");
        }
        if (pos == null || !(level.getBlockState(pos).getBlock() instanceof BedBlock)) {
            // A spawn point set before beds were remembered
            if (player.getRespawnPosition() == null || player.getRespawnDimension() != level.dimension())
                return Optional.empty();
            pos = player.getRespawnPosition();
            angle = player.getRespawnAngle();
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock))
            return Optional.empty();
        float facing = angle;
        return BedBlock.findStandUpPosition(EntityType.PLAYER, level, pos, state.getValue(BedBlock.FACING), angle)
                .map(stand -> new DimensionTransition(level, stand, Vec3.ZERO, facing, 0, DimensionTransition.DO_NOTHING));
    }

    private static void remember(ServerPlayer player, String kind, ServerLevel level, CompoundTag value) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag data = kept.getCompound(DATA);
        CompoundTag map = data.getCompound(kind);
        map.put(level.dimension().location().toString(), value);
        data.put(kind, map);
        kept.put(DATA, data);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    private static CompoundTag recall(ServerPlayer player, String kind, ServerLevel level) {
        CompoundTag map = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getCompound(kind);
        String key = level.dimension().location().toString();
        return map.contains(key) ? map.getCompound(key) : null;
    }
}
