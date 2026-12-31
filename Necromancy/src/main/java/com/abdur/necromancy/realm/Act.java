package com.abdur.necromancy.realm;

import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModFrost;
import com.abdur.necromancy.registry.ModRealm;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * One act of the story: its dimension, the frame that leads there, its far-off arena, its village and its boss. The
 * portal, the throne, the key and the building code are shared; a new act only fills in one of these.
 *
 * @param needs  what a player must carry to open the way, such as the drop of the act before; null for the first
 * @param throne where the throne stands, counted from the arena's centre and floor
 */
public record Act(String id, ResourceKey<Level> dimension, Supplier<Block> portal, Predicate<BlockState> bottom,
        Predicate<BlockState> side, Predicate<BlockState> top, @Nullable Supplier<Item> needs, Arena arena, BlockPos throne,
        Supplier<EntityType<? extends BossEntity>> boss, Supplier<Village.Plan> village) {

    /** Builds an act's arena around a brush centre. */
    public interface Arena {
        /** The height of the floor that suits the land there. */
        int floor(Brush brush);

        void build(Brush brush, int floor);

        /** The act's side challenge, out in the wilds; returns where its seal stands. */
        default BlockPos trial(Brush brush, Act act) {
            return Crypt.build(brush, act);
        }

        /** A rich find the villagers can sell a map to. */
        default BlockPos seam(Brush brush) {
            return Crypt.deposit(brush);
        }
    }

    private static final List<Act> ALL = new ArrayList<>();

    public static final Act FROST = register(new Act("frost", ModRealm.FROST_REALM, () -> ModRealm.FROST_PORTAL.get(),
            state -> state.is(Blocks.AMETHYST_BLOCK), state -> state.is(Blocks.PACKED_ICE), state -> state.is(Tags.Blocks.GLASS_BLOCKS),
            null, FrostCastle.ARENA, new BlockPos(0, 3, -23), () -> ModBosses.FROST_QUEEN.get(), () -> ModFrost.village()));

    public static Act register(Act act) {
        ALL.add(act);
        return act;
    }

    public static List<Act> all() {
        return ALL;
    }

    /** The act whose dimension this is, or null. */
    @Nullable
    public static Act in(ResourceKey<Level> dimension) {
        for (Act act : ALL)
            if (act.dimension == dimension)
                return act;
        return null;
    }

    /** The dimension of an act, or null when the server does not have it. */
    @Nullable
    public ServerLevel level(ServerLevel any) {
        return any.getServer().getLevel(dimension);
    }

    static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("necromancy", path));
    }
}
