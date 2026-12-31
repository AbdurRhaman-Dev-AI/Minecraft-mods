package com.abdur.necromancy.abyss;

import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.realm.VoidArena;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.registry.ModVoid;
import java.util.Comparator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where the road of Act IV lies, worked out from the two serpent altars, so that it also appears in a world whose realm
 * was built before. Each place is built once, when somebody first comes near, one place at a time.
 */
final class AbyssSites {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("necromancy_abyss",
            Comparator.comparingLong(ChunkPos::toLong), 1200);
    private static final String HEARD = "necromancy_abyss_shrines", TOLD = "necromancy_abyss_ocean";

    private static final class Data extends SavedData {
        @Nullable
        BlockPos temple;
        boolean ocean, spire;

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            if (tag.contains("Temple"))
                data.temple = BlockPos.of(tag.getLong("Temple"));
            data.ocean = tag.getBoolean("Ocean");
            data.spire = tag.getBoolean("Spire");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (temple != null)
                tag.putLong("Temple", temple.asLong());
            tag.putBoolean("Ocean", ocean);
            tag.putBoolean("Spire", spire);
            return tag;
        }
    }

    private AbyssSites() {
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 11
                || !(player.level() instanceof ServerLevel level) || level.dimension() != ModVoid.VOID_REALM
                || level.getServer().overworld() == null || player.isSpectator())
            return;
        Data data = level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_abyss");
        BlockPos cave = VoidSites.serpentArena(level, 0), sky = VoidSites.serpentArena(level, 1);
        if (cave != null) {
            if (data.temple == null)
                temple(level, player, data, cave);
            else
                shrines(level, player, data.temple);
        }
        if (sky != null)
            road(level, player, data, sky);
    }

    /** The temple stands where the cavern's stair comes up to the land. */
    private static void temple(ServerLevel level, ServerPlayer player, Data data, BlockPos altar) {
        int floor = altar.getY() - 1, middle = altar.getZ() + VoidArena.SERPENT_RADIUS - 6;
        int foot = middle + VoidArena.SERPENT_RADIUS - 1;
        if (!near(player, altar.getX(), foot + 40, 144) || !loaded(level, altar.getX(), foot + 40, 4))
            return;
        // Follow the stair's own steps to where they end
        int top = 0;
        for (int i = 0; i <= 70; i++) {
            if (!level.getBlockState(new BlockPos(altar.getX(), floor + Math.max(0, i - 4), foot + i)).is(Blocks.POLISHED_BLACKSTONE))
                break;
            top = i;
        }
        int height = floor + Math.max(0, top - 4);
        // A stair that was never finished, or has been torn down: leave the land alone
        if (height < floor + 30)
            return;
        Brush brush = new Brush(level, altar.getX(), foot + top);
        AbyssStructures.cavernMarks(brush, height, top);
        AbyssStructures.temple(brush, height);
        data.temple = brush.at(0, height, 0);
        data.setDirty();
    }

    /** Each shrine gives its echo the first time a traveller passes it. */
    private static void shrines(ServerLevel level, ServerPlayer player, BlockPos temple) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        int heard = kept.getInt(HEARD);
        if (heard == 15)
            return;
        SoundEvent[] echoes = {SoundEvents.GLASS_BREAK, SoundEvents.ANVIL_USE, SoundEvents.WOOD_BREAK,
                SoundEvents.ENDER_DRAGON_AMBIENT};
        for (int i = 0; i < 4; i++) {
            BlockPos shrine = temple.offset(AbyssStructures.SHRINES[i][0], 1, AbyssStructures.SHRINES[i][1]);
            if ((heard & 1 << i) != 0 || player.distanceToSqr(shrine.getX() + .5, shrine.getY(), shrine.getZ() + .5) > 30)
                continue;
            heard |= 1 << i;
            level.playSound(null, shrine, echoes[i], SoundSource.AMBIENT, i == 3 ? .25f : .7f, i == 3 ? .7f : .5f);
            level.sendParticles(ParticleTypes.SOUL, shrine.getX() + .5, shrine.getY() + 3, shrine.getZ() + .5, 30, .6, 1, .6, .02);
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.abyss.shrine." + i).withStyle(ChatFormatting.GRAY));
            if (heard == 15)
                player.sendSystemMessage(Component.translatable("dialogue.necromancy.abyss.shrine.all")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            kept.putInt(HEARD, heard);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            return;
        }
    }

    /** The ocean, then the spire on its far shore, joined by starlight to the stair of the sky arena. */
    private static void road(ServerLevel level, ServerPlayer player, Data data, BlockPos altar) {
        int centerZ = altar.getZ() + VoidArena.SERPENT_RADIUS - 6, floor = altar.getY() - 1;
        int spireX = altar.getX() + AbyssStructures.SPIRE_EAST;
        int spireZ = centerZ + VoidArena.SERPENT_RADIUS - 1 + AbyssStructures.BRIDGE_DOWN;
        int sea = level.getSeaLevel();
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.getBoolean(TOLD) && VoidSites.won(level) >= 1) {
            kept.putBoolean(TOLD, true);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            BlockPos mooring = new BlockPos(spireX + AbyssStructures.MOORING_EAST, sea + 1, spireZ);
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.abyss.ocean", RealmSites.way(player, mooring))
                    .append(" (x " + mooring.getX() + ", z " + mooring.getZ() + ")").withStyle(ChatFormatting.AQUA));
        }
        if (data.ocean && data.spire || !near(player, spireX + 30, spireZ, 208) || !loaded(level, spireX + 25, spireZ, 6))
            return;
        Brush brush = new Brush(level, spireX, spireZ);
        if (!data.ocean) {
            AbyssStructures.ocean(brush, sea);
            data.ocean = true;
        } else {
            // After the water, so that the far shore stands in it
            AbyssStructures.spire(brush, sea, floor - AbyssStructures.BRIDGE_DOWN);
            data.spire = true;
        }
        data.setDirty();
    }

    private static boolean near(ServerPlayer player, int x, int z, int range) {
        double dx = player.getX() - x, dz = player.getZ() - z;
        return dx * dx + dz * dz < (double) range * range;
    }

    /** Asks for the land within {@code radius} chunks; true once all of it is there. */
    private static boolean loaded(ServerLevel level, int x, int z, int radius) {
        ChunkPos middle = new ChunkPos(x >> 4, z >> 4);
        level.getChunkSource().addRegionTicket(TICKET, middle, radius + 1, middle);
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                if (level.getChunkSource().getChunkNow(middle.x + dx, middle.z + dz) == null)
                    return false;
        return true;
    }
}
